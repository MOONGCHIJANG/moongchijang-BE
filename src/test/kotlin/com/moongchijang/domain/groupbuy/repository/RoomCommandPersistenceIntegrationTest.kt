package com.moongchijang.domain.groupbuy.repository

import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditActorRole
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditEventType
import com.moongchijang.domain.groupbuy.domain.entity.RoomAuditSubjectType
import com.moongchijang.domain.groupbuy.domain.entity.RoomTransitionAuditLog
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.domain.store.domain.entity.DistrictType
import com.moongchijang.domain.store.domain.entity.RegionType
import com.moongchijang.domain.store.domain.entity.Store
import com.moongchijang.domain.user.domain.entity.AuthProvider
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.domain.user.domain.entity.UserRole
import com.moongchijang.global.config.QuerydslConfig
import com.moongchijang.global.config.TimeConfig
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceException
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.context.annotation.Import
import org.springframework.transaction.PlatformTransactionManager
import org.springframework.transaction.annotation.Propagation
import org.springframework.transaction.annotation.Transactional
import org.springframework.transaction.support.TransactionTemplate
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

@DataJpaTest(
    properties = [
        "spring.flyway.enabled=false",
        "spring.jpa.hibernate.ddl-auto=create-drop",
    ],
)
@Import(QuerydslConfig::class, TimeConfig::class)
class RoomCommandPersistenceIntegrationTest {

    @Autowired
    private lateinit var entityManager: EntityManager

    @Autowired
    private lateinit var groupBuyRepository: GroupBuyRepository

    @Autowired
    private lateinit var transactionManager: PlatformTransactionManager

    @Test
    fun `같은 총대와 멱등 키의 방은 하나만 저장된다`() {
        val organizer = persistUser("organizer@example.com")
        val store = persistStore()
        entityManager.persist(room(store, organizer, "room-create-1"))
        entityManager.flush()

        assertThatThrownBy {
            entityManager.persist(room(store, organizer, "room-create-1"))
            entityManager.flush()
        }.isInstanceOf(PersistenceException::class.java)
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `동시에 같은 멱등 키로 방을 만들면 하나만 저장된다`() {
        val organizerId = transactionTemplate().execute {
            val organizer = persistUser("concurrent@example.com")
            val store = persistStore()
            entityManager.flush()
            organizer.id to store.id
        }!!
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val attempts = (1..2).map {
                executor.submit(Callable {
                    start.await()
                    runCatching {
                        transactionTemplate().executeWithoutResult {
                            val organizer = entityManager.getReference(User::class.java, organizerId.first)
                            val store = entityManager.getReference(Store::class.java, organizerId.second)
                            entityManager.persist(room(store, organizer, "concurrent-create"))
                            entityManager.flush()
                        }
                    }.isSuccess
                })
            }
            start.countDown()

            val results = attempts.map { it.get() }
            val storedCount = transactionTemplate().execute {
                entityManager.createQuery(
                    "select count(groupBuy) from GroupBuy groupBuy where groupBuy.creationIdempotencyKey = :key",
                    java.lang.Long::class.java,
                ).setParameter("key", "concurrent-create").singleResult
            }

            assertThat(results.count { it }).isEqualTo(1)
            assertThat(storedCount).isEqualTo(1L)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    fun `동시 참여 수량 증가는 방 잠금으로 누락 없이 반영된다`() {
        val roomId = transactionTemplate().execute {
            val room = room(persistStore(), persistUser("locked@example.com"), "locked-create")
            entityManager.persist(room)
            entityManager.flush()
            room.id
        }!!
        val start = CountDownLatch(1)
        val executor = Executors.newFixedThreadPool(2)

        try {
            val increments = (1..2).map {
                executor.submit(Callable {
                    start.await()
                    transactionTemplate().executeWithoutResult {
                        groupBuyRepository.findWithLockById(roomId).orElseThrow().adjustCurrentQuantityBy(1)
                    }
                })
            }
            start.countDown()
            increments.forEach { it.get() }

            val currentQuantity = transactionTemplate().execute {
                entityManager.find(GroupBuy::class.java, roomId).currentQuantity
            }

            assertThat(currentQuantity).isEqualTo(3)
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun `같은 요청의 방 감사 이벤트는 하나만 저장된다`() {
        val organizer = persistUser("audit-organizer@example.com")
        val room = room(persistStore(), organizer, "room-create-2")
        entityManager.persist(room)
        entityManager.flush()
        entityManager.persist(auditLog(room, organizer, "request-42"))
        entityManager.flush()

        assertThatThrownBy {
            entityManager.persist(auditLog(room, organizer, "request-42"))
            entityManager.flush()
        }.isInstanceOf(PersistenceException::class.java)
    }

    private fun persistUser(email: String): User = User(
        provider = AuthProvider.EMAIL,
        email = email,
        passwordHash = "password",
        nickname = email.substringBefore('@').take(10),
        role = UserRole.BUYER,
        signupCompleted = true,
    ).also(entityManager::persist)

    private fun persistStore(): Store = Store(
        name = "테스트 매장",
        address = "서울 성동구",
        region = RegionType.SEOUL,
        district = DistrictType.SEOUL_SEONGSU_GEONDAE_GWANGJIN,
    ).also(entityManager::persist)

    private fun room(store: Store, organizer: User, key: String): GroupBuy = GroupBuy(
        store = store,
        organizer = organizer,
        productName = "테스트 상품",
        productDescription = "설명",
        price = 6_000,
        targetQuantity = 5,
        currentQuantity = 1,
        maxQuantity = 10,
        status = GroupBuyStatus.IN_PROGRESS,
        recruitmentStartAt = NOW,
        deadline = NOW.plusDays(2),
        pickupDate = NOW.toLocalDate().plusDays(3),
        pickupTimeStart = LocalTime.of(14, 0),
        pickupTimeEnd = LocalTime.of(15, 0),
        pickupLocation = "서울 성동구",
        creationIdempotencyKey = key,
    )

    private fun auditLog(room: GroupBuy, actor: User, requestId: String): RoomTransitionAuditLog = RoomTransitionAuditLog(
        groupBuy = room,
        subjectType = RoomAuditSubjectType.GROUP_BUY,
        subjectId = room.id,
        eventType = RoomAuditEventType.ROOM_CREATED,
        afterStatus = room.status.name,
        beforeQuantity = 0,
        afterQuantity = room.currentQuantity,
        beforeAmount = 0,
        afterAmount = room.price * room.currentQuantity,
        actor = actor,
        actorRole = RoomAuditActorRole.ORGANIZER,
        reasonCode = "ROOM_CREATE",
        requestId = requestId,
        occurredAt = NOW,
        createdAt = NOW,
    )

    private fun transactionTemplate() = TransactionTemplate(transactionManager)

    private companion object {
        val NOW: LocalDateTime = LocalDateTime.of(2026, 6, 1, 10, 0)
    }
}

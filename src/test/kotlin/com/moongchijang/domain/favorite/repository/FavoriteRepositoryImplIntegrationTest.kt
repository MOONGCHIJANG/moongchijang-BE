package com.moongchijang.domain.favorite.repository

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.favorite.domain.entity.Favorite
import com.moongchijang.domain.favorite.domain.repository.FavoriteRepository
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.product.domain.entity.ProductStorageType
import com.moongchijang.domain.store.domain.entity.DistrictType
import com.moongchijang.domain.store.domain.entity.RegionType
import com.moongchijang.domain.store.domain.entity.Store
import com.moongchijang.domain.user.domain.entity.AuthProvider
import com.moongchijang.domain.user.domain.entity.User
import com.moongchijang.domain.user.domain.entity.UserRole
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.data.domain.PageRequest
import org.springframework.test.context.ActiveProfiles
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class FavoriteRepositoryImplIntegrationTest {

    @Autowired
    private lateinit var favoriteRepository: FavoriteRepository

    @Autowired
    private lateinit var em: EntityManager

    @Test
    fun `상품 찜 목록 조회 시 product와 store를 함께 조회한다`() {
        val user = persistUser("favorite-user@test.com")
        val product = persistProduct()
        em.persist(Favorite(user = user, product = product))
        flushAndClear()

        val page = favoriteRepository.findWishlistFavorites(
            userId = user.id!!,
            sort = WishSortType.LATEST,
            pageable = PageRequest.of(0, 20),
        )

        assertThat(page.content).hasSize(1)
        assertThat(page.content.first().product!!.store.name).isEqualTo("찜 테스트 매장")
    }

    @Test
    fun `상품 연결이 없는 기존 공구 찜도 목록 조회에 포함한다`() {
        val user = persistUser("legacy-favorite-user@test.com")
        val groupBuy = persistLegacyGroupBuy()
        em.persist(Favorite(user = user, groupBuy = groupBuy))
        flushAndClear()

        val page = favoriteRepository.findWishlistFavorites(
            userId = user.id!!,
            sort = WishSortType.LATEST,
            pageable = PageRequest.of(0, 20),
        )

        assertThat(page.content).hasSize(1)
        assertThat(page.content.first().product).isNull()
        assertThat(page.content.first().groupBuy!!.id).isEqualTo(groupBuy.id)
    }

    private fun flushAndClear() {
        em.flush()
        em.clear()
    }

    private fun persistUser(email: String): User {
        val user = User(
            provider = AuthProvider.EMAIL,
            email = email,
            passwordHash = "pw",
            nickname = "tester",
            role = UserRole.BUYER,
            signupCompleted = true,
        )
        em.persist(user)
        return user
    }

    private fun persistProduct(): Product {
        val store = Store(
            name = "찜 테스트 매장",
            address = "서울 강남구",
            region = RegionType.SEOUL,
            district = DistrictType.SEOUL_GANGNAM_YEOKSAM_SAMSEONG,
        )
        em.persist(store)

        val product = Product(
            store = store,
            name = "테스트 상품",
            description = "설명",
            unitPrice = 10000,
            minQuantity = 2,
            maxQuantity = 100,
            preparationDays = 2,
            storageType = ProductStorageType.ROOM_TEMPERATURE,
            thumbnailKey = "products/test.jpg",
        )
        em.persist(product)
        return product
    }

    private fun persistLegacyGroupBuy(): GroupBuy {
        val store = Store(
            name = "기존 공구 찜 매장",
            address = "서울 강남구",
            region = RegionType.SEOUL,
            district = DistrictType.SEOUL_GANGNAM_YEOKSAM_SAMSEONG,
        )
        em.persist(store)
        return GroupBuy(
            store = store,
            productName = "기존 공구 상품",
            productDescription = "설명",
            price = 8_000,
            targetQuantity = 3,
            maxQuantity = 10,
            status = GroupBuyStatus.IN_PROGRESS,
            recruitmentStartAt = LocalDateTime.of(2026, 5, 20, 10, 0),
            deadline = LocalDateTime.of(2026, 5, 25, 21, 0),
            pickupDate = LocalDate.of(2026, 5, 27),
            pickupTimeStart = LocalTime.of(10, 0),
            pickupTimeEnd = LocalTime.of(12, 0),
            pickupLocation = "서울 강남구",
        ).also(em::persist)
    }
}

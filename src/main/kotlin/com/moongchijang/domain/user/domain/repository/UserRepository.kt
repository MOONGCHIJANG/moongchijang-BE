package com.moongchijang.domain.user.domain.repository

import com.moongchijang.domain.user.domain.entity.AuthProvider
import com.moongchijang.domain.user.domain.entity.User
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface UserRepository : JpaRepository<User, Long> {

    // 활성(미탈퇴) 유저 조회
    fun findByProviderAndProviderIdAndDeletedAtIsNull(
        provider: AuthProvider,
        providerId: String,
    ): User?

    // 탈퇴 유저 조회
    fun findByProviderAndProviderIdAndDeletedAtIsNotNull(
        provider: AuthProvider,
        providerId: String,
    ): User?

    fun findByProviderAndEmailHashAndDeletedAtIsNull(
        provider: AuthProvider,
        emailHash: String,
    ): User?

    fun existsByProviderAndEmailHashAndDeletedAtIsNull(
        provider: AuthProvider,
        emailHash: String,
    ): Boolean

    fun existsByNicknameAndDeletedAtIsNull(nickname: String): Boolean

    fun existsByNicknameAndIdNotAndDeletedAtIsNull(nickname: String, id: Long): Boolean

    fun findByIdAndDeletedAtIsNull(id: Long): User?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT user FROM User user WHERE user.id = :userId AND user.deletedAt IS NULL")
    fun findWithLockByIdAndDeletedAtIsNull(@Param("userId") userId: Long): User?

    fun findByIdInAndDeletedAtIsNull(ids: Collection<Long>): List<User>
}

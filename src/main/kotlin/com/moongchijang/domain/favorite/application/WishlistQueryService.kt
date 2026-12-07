package com.moongchijang.domain.favorite.application

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.favorite.application.dto.WishlistItemResponse
import com.moongchijang.domain.favorite.application.dto.WishlistPageResponse
import com.moongchijang.domain.favorite.domain.repository.FavoriteRepository
import com.moongchijang.domain.groupbuy.domain.repository.GroupBuyRepository
import com.moongchijang.global.time.kstToday
import com.moongchijang.global.util.S3ImageReferenceResolver
import org.slf4j.LoggerFactory
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock

@Service
class WishlistQueryService(
    private val favoriteRepository: FavoriteRepository,
    private val groupBuyRepository: GroupBuyRepository,
    private val s3ImageReferenceResolver: S3ImageReferenceResolver,
    private val clock: Clock,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    fun getWishlist(
        userId: Long,
        sort: WishSortType,
        pageable: Pageable,
    ): WishlistPageResponse {
        return getWishlist(
            userId = userId,
            sort = sort,
            pageable = pageable,
            today = clock.kstToday(),
        )
    }

    @Transactional(readOnly = true)
    fun getWishlist(
        userId: Long,
        sort: WishSortType,
        pageable: Pageable,
        today: java.time.LocalDate,
    ): WishlistPageResponse {
        log.info(
            "[WishlistQueryService] 상품 찜 목록 조회 시작: userId={}, sort={}, page={}, size={}",
            userId, sort, pageable.pageNumber, pageable.pageSize
        )

        val page = favoriteRepository.findWishlistFavorites(userId, sort, pageable)
        val activeRoomCounts = groupBuyRepository.countByProductIdInAndStatusIn(
            page.content.mapNotNull { it.product?.id },
        )
            .associate { it.productId to it.roomCount }
        val response = WishlistPageResponse.from(
            page = page,
            itemMapper = { favorite ->
                favorite.product?.let { product ->
                    WishlistItemResponse.from(
                        product = product,
                        thumbnailUrl = s3ImageReferenceResolver.resolveForRead(product.thumbnailKey),
                        pickupAvailableFrom = today.plusDays(product.preparationDays.toLong()),
                        activeTogetherRoomCount = activeRoomCounts[product.id] ?: 0,
                    )
                } ?: favorite.groupBuy?.let { groupBuy ->
                    WishlistItemResponse.fromLegacyGroupBuy(
                        groupBuy = groupBuy,
                        thumbnailUrl = s3ImageReferenceResolver.resolveForRead(groupBuy.thumbnailKey),
                    )
                } ?: error("Favorite must reference a product or group buy")
            },
        )

        log.info(
            "[WishlistQueryService] 상품 찜 목록 조회 완료: userId={}, totalElements={}, totalPages={}, page={}, size={}",
            userId, response.totalElements, response.totalPages, response.number, response.size
        )

        return response
    }
}

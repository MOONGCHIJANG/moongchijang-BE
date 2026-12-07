package com.moongchijang.domain.favorite.application.dto

import com.moongchijang.domain.product.domain.entity.Product
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDate

@Schema(description = "찜 목록 카드 아이템")
data class WishlistItemResponse(

    @field:Schema(description = "찜 대상 유형", example = "PRODUCT")
    val targetType: WishlistTargetType,

    @field:Schema(description = "상품 ID. 레거시 공구 찜이면 null", example = "101")
    val productId: Long?,

    @field:Schema(description = "레거시 공구 ID. 상품 찜이면 null", example = "201")
    val groupBuyId: Long?,

    @field:Schema(description = "대표 썸네일 URL")
    val thumbnailUrl: String?,

    @field:Schema(description = "매장명", example = "사이드템포")
    val storeName: String,

    @field:Schema(description = "지역 라벨", example = "서울")
    val regionLabel: String,

    @field:Schema(description = "상품명", example = "두쭌쿠 오리지널 1개")
    val productName: String,

    @field:Schema(description = "상품 단가", example = "18000")
    val unitPrice: Int,

    @field:Schema(description = "최소 구매 수량", example = "2")
    val minQuantity: Int,

    @field:Schema(description = "픽업 가능 시작일", example = "2026-05-25")
    val pickupAvailableFrom: LocalDate,

    @field:Schema(description = "진행 중인 함께 사기 방 수", example = "3")
    val activeTogetherRoomCount: Long,

    @field:Schema(description = "찜 여부", example = "true")
    val isWishlisted: Boolean,
) {
    companion object {
        fun from(
            product: Product,
            thumbnailUrl: String?,
            pickupAvailableFrom: LocalDate,
            activeTogetherRoomCount: Long,
        ): WishlistItemResponse {
            return WishlistItemResponse(
                targetType = WishlistTargetType.PRODUCT,
                productId = product.id,
                groupBuyId = null,
                thumbnailUrl = thumbnailUrl,
                storeName = product.store.name,
                regionLabel = product.store.region.label,
                productName = product.name,
                unitPrice = product.unitPrice,
                minQuantity = product.minQuantity,
                pickupAvailableFrom = pickupAvailableFrom,
                activeTogetherRoomCount = activeTogetherRoomCount,
                isWishlisted = true,
            )
        }

        fun fromLegacyGroupBuy(
            groupBuy: GroupBuy,
            thumbnailUrl: String?,
        ): WishlistItemResponse = WishlistItemResponse(
            targetType = WishlistTargetType.LEGACY_GROUP_BUY,
            productId = null,
            groupBuyId = groupBuy.id,
            thumbnailUrl = thumbnailUrl,
            storeName = groupBuy.store.name,
            regionLabel = groupBuy.store.region.label,
            productName = groupBuy.productName,
            unitPrice = groupBuy.price,
            minQuantity = groupBuy.minQuantity ?: groupBuy.targetQuantity,
            pickupAvailableFrom = groupBuy.pickupDate,
            activeTogetherRoomCount = if (groupBuy.status in ACTIVE_ROOM_STATUSES) 1 else 0,
            isWishlisted = true,
        )

        private val ACTIVE_ROOM_STATUSES = setOf(GroupBuyStatus.IN_PROGRESS, GroupBuyStatus.ACHIEVED)
    }
}

package com.moongchijang.domain.favorite.domain.repository

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.favorite.domain.entity.Favorite
import com.moongchijang.domain.favorite.domain.entity.QFavorite.favorite
import com.moongchijang.domain.groupbuy.domain.entity.GroupBuyStatus
import com.moongchijang.domain.groupbuy.domain.entity.QGroupBuy
import com.moongchijang.domain.groupbuy.domain.entity.QGroupBuy.groupBuy
import com.moongchijang.domain.product.domain.entity.QProduct.product
import com.moongchijang.domain.store.domain.entity.QStore
import com.querydsl.core.types.OrderSpecifier
import com.querydsl.jpa.impl.JPAQueryFactory
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Repository

@Repository
class FavoriteRepositoryImpl(
    private val queryFactory: JPAQueryFactory,
) : FavoriteRepositoryCustom {

    override fun findWishlistFavorites(
        userId: Long,
        sort: WishSortType,
        pageable: Pageable,
    ): Page<Favorite> {
        val where = favorite.user.id.eq(userId)
        val productStore = QStore("wishlistProductStore")
        val groupBuyStore = QStore("wishlistGroupBuyStore")
        val contentQuery = queryFactory
            .select(favorite)
            .from(favorite)
            .leftJoin(favorite.product, product).fetchJoin()
            .leftJoin(product.store, productStore).fetchJoin()
            .leftJoin(favorite.groupBuy, groupBuy).fetchJoin()
            .leftJoin(groupBuy.store, groupBuyStore).fetchJoin()

        if (sort == WishSortType.POPULAR) {
            val activeGroupBuy = QGroupBuy("wishlistActiveGroupBuy")
            contentQuery
                .leftJoin(activeGroupBuy).on(
                    activeGroupBuy.product.eq(product)
                        .and(activeGroupBuy.status.`in`(ACTIVE_ROOM_STATUSES)),
                )
                .where(where)
                .groupBy(favorite.id)
                .orderBy(activeGroupBuy.id.count().desc(), favorite.id.desc())
        } else {
            contentQuery
                .where(where)
                .orderBy(*buildOrderSpecifiers(sort).toTypedArray())
        }

        val content = contentQuery
            .offset(pageable.offset)
            .limit(pageable.pageSize.toLong())
            .fetch()

        val total = queryFactory
            .select(favorite.count())
            .from(favorite)
            .where(where)
            .fetchOne() ?: 0L

        return PageImpl(content, pageable, total)
    }

    private fun buildOrderSpecifiers(sort: WishSortType): List<OrderSpecifier<*>> {
        return when (sort) {
            WishSortType.LATEST -> listOf(
                favorite.createdAt.desc(),
                favorite.id.desc(),
            )
            WishSortType.POPULAR -> error("POPULAR 정렬은 활성 함께 사기 방 조인이 필요합니다.")
            WishSortType.PRICE_ASC -> listOf(
                product.unitPrice.asc(),
                favorite.id.desc(),
            )
        }
    }

    companion object {
        private val ACTIVE_ROOM_STATUSES = setOf(GroupBuyStatus.IN_PROGRESS, GroupBuyStatus.ACHIEVED)
    }
}

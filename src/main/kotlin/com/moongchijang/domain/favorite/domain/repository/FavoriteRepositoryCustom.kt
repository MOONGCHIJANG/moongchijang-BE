package com.moongchijang.domain.favorite.domain.repository

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.product.domain.entity.Product
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.time.LocalDateTime

interface FavoriteRepositoryCustom {

    fun findWishlistProducts(
        userId: Long,
        sort: WishSortType,
        pageable: Pageable,
    ): Page<Product>
}

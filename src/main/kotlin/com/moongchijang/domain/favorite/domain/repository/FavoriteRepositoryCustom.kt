package com.moongchijang.domain.favorite.domain.repository

import com.moongchijang.domain.favorite.application.dto.WishSortType
import com.moongchijang.domain.favorite.domain.entity.Favorite
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import java.time.LocalDateTime

interface FavoriteRepositoryCustom {

    fun findWishlistFavorites(
        userId: Long,
        sort: WishSortType,
        pageable: Pageable,
    ): Page<Favorite>
}

package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerProfile
import org.springframework.data.jpa.repository.JpaRepository

interface OrganizerProfileRepository : JpaRepository<OrganizerProfile, Long>

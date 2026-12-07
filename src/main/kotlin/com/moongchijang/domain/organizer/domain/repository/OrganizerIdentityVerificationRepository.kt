package com.moongchijang.domain.organizer.domain.repository

import com.moongchijang.domain.organizer.domain.entity.OrganizerIdentityVerification
import org.springframework.data.jpa.repository.JpaRepository

interface OrganizerIdentityVerificationRepository : JpaRepository<OrganizerIdentityVerification, Long>

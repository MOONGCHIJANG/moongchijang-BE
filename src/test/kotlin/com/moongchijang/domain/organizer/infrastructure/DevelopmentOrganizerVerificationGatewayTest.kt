package com.moongchijang.domain.organizer.infrastructure

import com.moongchijang.global.exception.CustomException
import com.moongchijang.global.exception.ErrorCode
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class DevelopmentOrganizerVerificationGatewayTest {
    private val gateway = DevelopmentOrganizerVerificationGateway()

    @Test
    fun `개발용 본인인증 결과를 반환한다`() {
        val result = gateway.verifyIdentity("dev-identity-jun")

        assertThat(result.provider).isEqualTo("DEV")
        assertThat(result.legalName).isEqualTo("이준교")
    }

    @Test
    fun `개발용 계좌 예금주 조회 결과를 반환한다`() {
        val result = gateway.verifyAccountHolder("004", "110123456789")

        assertThat(result.accountHolderName).isEqualTo("이준교")
    }

    @Test
    fun `등록되지 않은 개발용 인증 식별자는 실패한다`() {
        val exception = assertThrows<CustomException> {
            gateway.verifyIdentity("unknown")
        }

        assertThat(exception.errorCode).isEqualTo(ErrorCode.ORGANIZER_VERIFICATION_FAILED)
    }
}

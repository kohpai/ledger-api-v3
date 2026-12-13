package org.forestware.expenseledger.config

import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.get
import kotlin.test.Test

@ControllerTest
@AutoConfigureMockMvc
class LivenessProbeTest(
    @Autowired private val mockMvc: MockMvc,
    @Autowired private val databaseLogin: DatabaseLoginHealthIndicator,
) {
    @MockitoBean
    private lateinit var jwtDecoder: JwtDecoder

    @Test
    fun `liveness includes the database login check without a token`() {
        databaseLogin.check()

        mockMvc.get("/actuator/health/liveness").andExpect {
            status { isOk() }
            jsonPath("$.components.databaseLogin.status") { value("UP") }
        }
    }
}

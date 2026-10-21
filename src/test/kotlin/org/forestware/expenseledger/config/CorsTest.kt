package org.forestware.expenseledger.config

import org.mockito.Mockito
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.security.oauth2.jwt.BadJwtException
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.test.context.TestPropertySource
import org.springframework.test.context.bean.override.mockito.MockitoBean
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.options
import org.springframework.test.web.servlet.post
import kotlin.test.Test

@ControllerTest
@AutoConfigureMockMvc
@TestPropertySource(
    properties = ["ledger.cors.allowed-origins=http://localhost:5173"],
)
class CorsTest(@Autowired private val mockMvc: MockMvc) {
    @MockitoBean
    private lateinit var jwtDecoder: JwtDecoder

    @Test
    fun `preflight from an allowed origin passes without a token`() {
        mockMvc
            .options("/graphql") {
                header("Origin", "http://localhost:5173")
                header("Access-Control-Request-Method", "POST")
                header(
                    "Access-Control-Request-Headers",
                    "authorization,content-type",
                )
            }.andExpect {
                status { isOk() }
                header {
                    string(
                        "Access-Control-Allow-Origin",
                        "http://localhost:5173",
                    )
                }
            }
    }

    @Test
    fun `preflight from another origin is rejected`() {
        mockMvc
            .options("/graphql") {
                header("Origin", "http://evil.example")
                header("Access-Control-Request-Method", "POST")
            }.andExpect {
                status { isForbidden() }
                header { doesNotExist("Access-Control-Allow-Origin") }
            }
    }

    @Test
    fun `cross-origin request with a bad token is still unauthorized`() {
        Mockito
            .`when`(jwtDecoder.decode("bad-token"))
            .thenThrow(BadJwtException("bad"))

        mockMvc
            .post("/graphql") {
                header("Origin", "http://localhost:5173")
                header("Authorization", "Bearer bad-token")
            }.andExpect {
                status { isUnauthorized() }
            }
    }
}

package org.forestware.expenseledger.graphql

import org.junit.platform.commons.logging.LoggerFactory
import org.mockito.Mockito
import org.springframework.core.io.ClassPathResource
import org.springframework.graphql.support.ResourceDocumentSource
import org.springframework.graphql.test.tester.HttpGraphQlTester
import org.springframework.security.oauth2.jwt.Jwt
import org.springframework.security.oauth2.jwt.JwtDecoder
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken
import java.time.Duration

abstract class WithMockJwt(private val prototypeTester: HttpGraphQlTester) {
    private val logger = LoggerFactory.getLogger(this::class.java)

    protected abstract val jwtDecoder: JwtDecoder

    private lateinit var _authentication: JwtAuthenticationToken

    /**
     * Returns the authentication token for the current user.
     * Subject to change whenever `createTester()` is called.
     */
    val authentication: JwtAuthenticationToken
        get() = _authentication

    protected fun createJwt(subject: String): Jwt =
        Jwt
            .withTokenValue("token-$subject")
            .header("alg", "RS256")
            .subject(subject)
            .claim("sub", subject)
            .build()

    protected fun createTester(
        subject: String = "user-${randomSubject(10)}",
    ): HttpGraphQlTester {
        val jwt = createJwt(subject)
        _authentication = JwtAuthenticationToken(jwt)

        Mockito.`when`(jwtDecoder.decode("token-$subject")).thenReturn(jwt)

        return prototypeTester
            .mutate()
            .webTestClient { client ->
                client
                    .filter { request, next ->
                        logger.debug {
                            "Request: ${request.method()} ${request.url()}"
                        }
                        request.headers().forEach { name, values ->
                            values.forEach { value ->
                                logger.debug { "Header: $name=$value" }
                            }
                        }
                        next.exchange(request)
                            .doOnNext { response ->
                                logger.debug {
                                    "Response headers: ${response.headers()}"
                                }
                            }
                    }
                    .defaultHeaders { headers ->
                        headers.setBearerAuth("token-$subject")
                    }
                    .responseTimeout(Duration.ofMinutes(1))
            }
            .documentSource(
                ResourceDocumentSource(
                    listOf(
                        ClassPathResource("graphql-test/mutations/"),
                        ClassPathResource("graphql-test/queries/"),
                    ),
                    ResourceDocumentSource.FILE_EXTENSIONS,
                ),
            )
            .build()
    }

    protected fun randomSubject(len: Int): String {
        val charset = ('a'..'z') + ('A'..'Z') + ('0'..'9')
        return (1..len)
            .map { charset.random() }
            .joinToString("")
    }
}

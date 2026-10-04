package org.forestware.expenseledger.config

import org.forestware.expenseledger.application.CreateAppUserFilter
import org.springframework.boot.web.servlet.FilterRegistrationBean
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.core.annotation.Order
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.access.intercept.AuthorizationFilter

@Configuration
class SecurityConfig(private val createAppUserFilter: CreateAppUserFilter) {
    // Kubelet probes these paths and can't present a bearer token. This chain
    // has no resource server and no CreateAppUserFilter — nothing to
    // authenticate, nobody to provision. Everything else (including the rest of
    // /actuator/**) falls through to the authenticated chain below.
    @Bean
    @Order(1)
    fun probeSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            securityMatcher(
                "/actuator/health/liveness",
                "/actuator/health/readiness",
            )
            authorizeHttpRequests {
                authorize(anyRequest, permitAll)
            }
        }
        return http.build()
    }

    @Bean
    @Order(2)
    fun appSecurityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            // Disable the auto-generated form login and HTTP Basic
            formLogin { disable() }
            httpBasic { disable() }

            authorizeHttpRequests {
                authorize(anyRequest, authenticated)
            }

            oauth2ResourceServer {
                jwt { }
            }

            // After AuthorizationFilter, so it only runs once the request is
            // known to be authenticated — the principal is always a JWT here.
            addFilterAfter<AuthorizationFilter>(createAppUserFilter)
        }
        return http.build()
    }

    // CreateAppUserFilter is a @Component OncePerRequestFilter, which Spring Boot
    // would otherwise also auto-register in the root servlet chain for every
    // request. Disable that; it only belongs in the chain above.
    @Bean
    fun createAppUserFilterRegistration(
        filter: CreateAppUserFilter,
    ): FilterRegistrationBean<CreateAppUserFilter> =
        FilterRegistrationBean(filter).apply { isEnabled = false }
}

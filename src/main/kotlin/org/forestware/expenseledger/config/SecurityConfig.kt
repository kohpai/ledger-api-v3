package org.forestware.expenseledger.config

import org.forestware.expenseledger.application.CreateAppUserFilter
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.security.config.annotation.web.builders.HttpSecurity
import org.springframework.security.config.annotation.web.invoke
import org.springframework.security.web.SecurityFilterChain
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter

@Configuration
class SecurityConfig(private val createAppUserFilter: CreateAppUserFilter) {
    @Bean
    fun securityFilterChain(http: HttpSecurity): SecurityFilterChain {
        http {
            // Disable the auto-generated form login and HTTP Basic
            formLogin { disable() }
            httpBasic { disable() }

            authorizeHttpRequests {
                // Kubelet probes these paths and can't present a bearer token.
                // Everything else under /actuator/** stays authenticated.
                authorize("/actuator/health/liveness", permitAll)
                authorize("/actuator/health/readiness", permitAll)
                authorize(anyRequest, authenticated)
            }

            oauth2ResourceServer {
                jwt { }
            }

            addFilterAfter<AnonymousAuthenticationFilter>(createAppUserFilter)
        }
        return http.build()
    }
}

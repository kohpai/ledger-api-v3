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

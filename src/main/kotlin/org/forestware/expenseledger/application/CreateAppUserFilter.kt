package org.forestware.expenseledger.application

import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class CreateAppUserFilter(private val appUserRepository: AppUserRepository) :
    OncePerRequestFilter() {
    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain,
    ) {
        // Registered after AuthorizationFilter in the authenticated chain only
        // (see SecurityConfig), so the request is always JWT-authenticated here.
        val subject = getSubjectFromAuthUser()

        if (!appUserRepository.existsByProviderUserId(subject)) {
            appUserRepository.save(AppUser(subject))
        }

        filterChain.doFilter(request, response)
    }

    // Non-probe actuator endpoints (info, prometheus) are authenticated but are
    // hit by monitoring principals that shouldn't get a ledger user row.
    override fun shouldNotFilter(request: HttpServletRequest): Boolean =
        request.servletPath.startsWith("/actuator/")
}

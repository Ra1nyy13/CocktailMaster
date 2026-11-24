package com.cocktailmaster

import io.ktor.server.application.*
import io.ktor.server.auth.*
import java.security.MessageDigest

fun Application.configureAuthentication(adminToken: String) {
    install(Authentication) {
        bearer("admin") {
            realm = "\"admin\""
            authenticate { credential ->
                if (MessageDigest.isEqual(adminToken.toByteArray(), credential.token.toByteArray())) {
                    UserIdPrincipal("admin")
                } else null
            }
        }
    }
}

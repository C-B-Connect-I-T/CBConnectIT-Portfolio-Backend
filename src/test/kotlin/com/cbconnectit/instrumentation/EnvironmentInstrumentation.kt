package com.cbconnectit.instrumentation

import com.cbconnectit.domain.models.Environment

object EnvironmentInstrumentation {

    fun givenAnEnvironment(clientUrl: String = "https://cb-connect-it.com") = Environment(
        clientUrl = clientUrl,
        jwtSecret = "secret",
        databaseUrl = "jdbc:sqlite::memory:",
        databaseUsername = "",
        databasePassword = "",
        adminSeedEmail = "admin@example.com",
        adminSeedPassword = "password"
    )
}

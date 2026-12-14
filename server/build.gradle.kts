plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

kotlin {
    jvmToolchain(17)
}

application {
    mainClass.set("ua.kpi.evcharge.server.ServerMainKt")
}

dependencies {
    implementation(project(":core"))
    val ktor = "2.3.13"
    implementation("io.ktor:ktor-server-core-jvm:$ktor")
    implementation("io.ktor:ktor-server-netty-jvm:$ktor")
    implementation("io.ktor:ktor-server-content-negotiation-jvm:$ktor")
    implementation("io.ktor:ktor-serialization-gson-jvm:$ktor")
    implementation("org.xerial:sqlite-jdbc:3.47.2.0")
    implementation("org.slf4j:slf4j-simple:2.0.16")
    testImplementation(libs.junit)
    testImplementation("io.ktor:ktor-server-test-host-jvm:$ktor")
    testImplementation("io.ktor:ktor-client-content-negotiation-jvm:$ktor")
}

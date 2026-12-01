plugins {
    id("org.jetbrains.kotlin.jvm")
    id("io.gitlab.arturbosch.detekt")
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("org.json:json:20231013")
    testImplementation("junit:junit:4.13.2")
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("$rootDir/config/detekt/detekt.yml")
    autoCorrect = false
}

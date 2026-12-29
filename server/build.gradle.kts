plugins {
    kotlin("jvm")
    application
}
dependencies {
    implementation(project(":shared"))
    implementation("io.ktor:ktor-server-cio-jvm:3.2.3")
    implementation("io.ktor:ktor-server-websockets-jvm:3.2.3")
    runtimeOnly("org.slf4j:slf4j-simple:2.0.17")
    testImplementation(kotlin("test"))
}
application { mainClass.set("study.loop.ServerKt") }

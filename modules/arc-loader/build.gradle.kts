plugins {
    id("arc.module")
}

description = "ARCCore Module Loader — isolated ClassLoader management"

dependencies {
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin:2.18.3")

    // Eclipse Aether (Maven Resolver) — transitive dependency resolution for module libraries.
    // maven-resolver-provider wires the Maven POM reader (MavenRepositorySystemUtils) so POMs
    // are read and transitive deps discovered; connector-basic + transport-http do the download.
    // `compileOnly`: this whole tree is heavy (~8MB), so it is NOT bundled into the arc-core
    // shadow jar — Paper's plugin library loader provides it at runtime (arc-core plugin.yml
    // `libraries:`). Keep these coordinates in sync with that `libraries:` block.
    compileOnly("org.apache.maven:maven-resolver-provider:3.9.6")
    compileOnly("org.apache.maven.resolver:maven-resolver-connector-basic:1.9.18")
    compileOnly("org.apache.maven.resolver:maven-resolver-transport-http:1.9.18")

    testImplementation(kotlin("test"))
    testImplementation("org.junit.jupiter:junit-jupiter-api:5.11.4")
    testImplementation("org.junit.jupiter:junit-jupiter-params:5.11.4")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:5.11.4")
}

tasks.test {
    useJUnitPlatform()
}

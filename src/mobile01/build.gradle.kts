ext {
    set("bundleName", "NewsHub: Mobile01")
    set("bundleVersionCode", 11)
    set("bundleVersionName", "0.1.10")
}
apply(from = "$rootDir/bundle.gradle")

dependencies {
    add("implementation", project(":src:mobile01-source"))
}

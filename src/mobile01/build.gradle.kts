ext {
    set("bundleName", "NewsHub: Mobile01")
    set("bundleVersionCode", 13)
    set("bundleVersionName", "0.1.12")
}
apply(from = "$rootDir/bundle.gradle")

dependencies {
    add("implementation", project(":src:mobile01-source"))
}

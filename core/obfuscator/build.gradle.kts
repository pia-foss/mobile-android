plugins {
    alias(libs.plugins.pia.android.library)
}

android {
    namespace = "com.kape.obfuscator.core"
}

// The surviving mutants are coroutine code generated for suspendCancellableCoroutine, which no test can kill.
pitest {
    mutationThreshold.set(65)
}

dependencies {
    implementation(libs.mobile.android.obfuscation.proxy)
    implementation(libs.coroutines.android)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.annotations)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.bundles.junit5.bundle)
    testRuntimeOnly(libs.bundles.junit5.runtime.bundle)
    testImplementation(libs.coroutines.test)
}
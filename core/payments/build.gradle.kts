plugins {
    alias(libs.plugins.pia.android.library)
}

android {
    namespace = "com.kape.payments"
}

pitest {
    // Looking for tests in SubscriptionPrefs loads Prefs, which needs Tink: not on this module's classpath.
    targetTests.set(setOf("com.kape.*Test"))
    // SubscriptionPrefs needs a real DataStore; serializers are generated.
    excludedClasses.set(setOf("com.kape.payments.data.SubscriptionPrefs*", "com.kape.*\$\$serializer"))
    mutationThreshold.set(65)
}

dependencies {
    implementation(project(":core:contracts"))
    implementation(project(":core:account"))
    implementation(project(":core:localprefs:prefs"))
    implementation(libs.bundles.serialization.bundle)
    implementation(libs.coroutines.android)
    api(libs.billing.google)

    implementation(platform(libs.koin.bom))
    implementation(libs.koin.core)
    implementation(libs.koin.annotations)

    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.bundles.junit5.bundle)
    testRuntimeOnly(libs.bundles.junit5.runtime.bundle)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.mockk)
}
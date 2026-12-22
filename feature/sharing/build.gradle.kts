plugins {
    id("lexicon.kmp.feature-ui")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":platforms"))
            implementation(project(":utils"))
        }
    }
}

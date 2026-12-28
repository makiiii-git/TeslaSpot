import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

/**
 * リリース署名。鍵とパスワードはリポジトリに置かない。
 *
 * 次の順に探し、最初に見つかった値を使う。
 *   1. 環境変数 TESLASPOT_STORE_FILE / TESLASPOT_STORE_PASSWORD /
 *      TESLASPOT_KEY_ALIAS / TESLASPOT_KEY_PASSWORD（GitHub Actions はこちら）
 *   2. プロジェクト直下の keystore.properties（ローカル用、.gitignore 済み）
 *
 * 4 つ揃っていなければ署名設定を作らない（assembleRelease は未署名 APK になる）。
 *
 * GitHub から入れ直して「上書きインストール」するには、毎回同じ鍵で署名する
 * 必要がある。鍵をなくすと、アンインストールしてから入れ直すしかなくなる。
 */
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

fun signingValue(env: String, key: String): String? =
    System.getenv(env)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(key)?.takeIf { it.isNotBlank() }

val signStoreFile = signingValue("TESLASPOT_STORE_FILE", "storeFile")
val signStorePassword = signingValue("TESLASPOT_STORE_PASSWORD", "storePassword")
val signKeyAlias = signingValue("TESLASPOT_KEY_ALIAS", "keyAlias")
val signKeyPassword = signingValue("TESLASPOT_KEY_PASSWORD", "keyPassword")
val canSign = listOf(signStoreFile, signStorePassword, signKeyAlias, signKeyPassword).all { it != null } &&
    rootProject.file(signStoreFile!!).exists()

android {
    namespace = "io.github.makiiii_git.tsunaguruma"
    compileSdk = 36

    defaultConfig {
        // CompanionDeviceService の onDeviceAppeared(AssociationInfo) と
        // Bluetooth Classic の接続検知が揃うのが Android 13。
        minSdk = 33
        targetSdk = 36
    }

    /**
     * 配布先ごとの違い（コードは src/github と src/play）。
     *
     *   github: TeslaSpot。無料。アップデートの確認と、ユーザー補助を必要なときだけ ON にする機能
     *           （PayPay 対策）がある。いまの設計のまま、不具合の修正だけを行う
     *   play:   ツナグルマ。無料で 5 回つながった後は、買い切りのプレミアムが要る（License）。
     *           アップデートの確認は無い（Play のポリシーで禁止）。必要なときだけ ON は、上級者向けに Shizuku で許可する。ユーザー補助の説明と同意が要る
     *
     * applicationId を分けているのは、GitHub 版が Play の自動更新で Play 版に
     * 置き換わらないようにするため。
     */
    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            applicationId = "io.github.makiiii_git.teslaspot"
            // release.yml は、このファイルで最初に出てくる versionName を読む
            versionCode = 6
            versionName = "0.6.0"
            buildConfigField("boolean", "A11Y_CONSENT_REQUIRED", "false")
            buildConfigField("String", "PREFS_NAME", "\"teslaspot\"")
        }
        create("play") {
            dimension = "store"
            // 公開した後は変えられない
            applicationId = "io.github.makiiii_git.tsunaguruma"
            versionCode = 5
            versionName = "1.2.0"
            buildConfigField("boolean", "A11Y_CONSENT_REQUIRED", "true")
            buildConfigField("String", "PREFS_NAME", "\"settings\"")
        }
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        if (canSign) {
            create("release") {
                storeFile = rootProject.file(signStoreFile!!)
                storePassword = signStorePassword
                keyAlias = signKeyAlias
                keyPassword = signKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (canSign) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    "playImplementation"("com.android.billingclient:billing:8.3.0")
    "playImplementation"("dev.rikka.shizuku:api:13.1.5")
    "playImplementation"("dev.rikka.shizuku:provider:13.1.5")
    constraints {
        "playImplementation"("androidx.fragment:fragment:1.8.9") {
            because("課金ライブラリが連れてくる 1.1.0 は古いと、Play Console が通知するため")
        }
    }
    testImplementation("junit:junit:4.13.2")
}

if (!canSign) {
    logger.lifecycle("TeslaSpot: 署名情報が揃っていないため、release は未署名になります")
}

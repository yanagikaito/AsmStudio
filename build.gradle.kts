plugins {
    java
    application
}

repositories {
    mavenCentral()
}

val asmVersion = "9.8" // 必要なら最新版に更新
dependencies {
    implementation("org.ow2.asm:asm:$asmVersion")
    implementation("org.ow2.asm:asm-tree:$asmVersion")
    implementation("org.ow2.asm:asm-util:$asmVersion") // ← これを追加
}

application {
    mainClass.set("org.example.AsmSwingEditor")
}
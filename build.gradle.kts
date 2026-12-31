import gg.meza.stonecraft.mod

plugins {
    id("gg.meza.stonecraft")
}

modSettings {
    clientOptions {
        fov = 90
        guiScale = 3
        narrator = false
        darkBackground = true
        musicVolume = 0.0
    }

    variableReplacements =
        mapOf(
            "minecraftVersionVirtual" to stonecutter.current.version,
            "forgeLoaderVersion" to
                if (project.mod.isForge) {
                    project.mod
                        .prop("forge_version")
                        .substringAfter("-")
                        .substringBefore(".")
                } else if (stonecutter.current.version == "1.20.1" && project.mod.isNeoforge) {
                    // NeoForge 1.20.1 仍由 FML 47 读取 META-INF/mods.toml，并声明对 forge 的依赖。
                    project.mod
                        .prop("neoforge_version")
                        .substringAfter("-")
                        .substringBefore(".")
                } else {
                    ""
                },
        )
}

publishMods {
    modrinth {
        if (mod.isFabric) requires("fabric-api")
        environment.set(CLIENT_OR_SERVER_PREFERS_BOTH)
    }

    curseforge {
        client = true
        server = true
        if (mod.isFabric) requires("fabric-api")
    }
}

// ---------------------------------------------------------------------------
// P2PC 专属构建配置
// 注意：这个 build 脚本会被应用到每一个版本-加载器子项目（Stonecutter 的
// includeBuild 模型），所以这里的配置直接作用于「当前项目」，不要再套 subprojects {}。
// ---------------------------------------------------------------------------

plugins.withId("java") {
    // NeoForge 1.20.1（47.x）仍是基于 Forge 47 的旧架构：FML 与运行时仍走 SRG，
    // Loom 的 NEOFORGE 平台却假定 Mojang 运行时（不注册 SrgProvider，会在重映射
    // FML loader 时 NPE）。这里让 Loom 按 FORGE 平台处理这个节点；模组元数据、
    // Stonecraft 的 loader 判断仍保持 neoforge。platform 是懒读取的 extra，
    // 必须在任何 getPlatform() 之前改掉。
    if (stonecutter.current.version == "1.20.1" && project.mod.isNeoforge) {
        project.extra["loom.platform"] = "forge"
        // 插件 apply 期间（Stonecraft 配置 run 时）平台的 Lazy provider 已被求值并缓存成
        // NEOFORGE，仅改 extra 不够；把 extension 里的 platform provider 一起换成 FORGE。
        val loomExtension = project.extensions.getByName("loom")
        var platformOwner: Class<*>? = loomExtension.javaClass
        while (platformOwner != null && platformOwner.declaredFields.none { it.name == "platform" }) {
            platformOwner = platformOwner.superclass
        }
        checkNotNull(platformOwner) { "[p2pc] 找不到 Loom 的 platform provider 字段" }
        val platformField = platformOwner.getDeclaredField("platform")
        platformField.isAccessible = true
        platformField.set(loomExtension, project.provider { net.fabricmc.loom.util.ModPlatform.FORGE })
        // LoomConfigurations 在插件 apply 时已按 NEOFORGE 跑过，不会再有 `forge` 配置；
        // 按 Loom 的 Role.RESOLVABLE + 非传递配置手动补一个，并补齐它当时没加的 Forge 专属工具依赖。
        val forgeConfiguration = configurations.maybeCreate("forge")
        forgeConfiguration.isCanBeConsumed = false
        forgeConfiguration.isCanBeResolved = true
        forgeConfiguration.isTransitive = false
        dependencies.add("forgeExtra", "dev.architectury:architectury-naming-service:2.0.9")
        dependencies.add("forgeExtra", "dev.architectury:architectury-mixin-remapper-service:2.0.9")
        dependencies.add("forgeExtra", "dev.architectury:mcp-annotations:2.0.9")
    }

    // Forge/NeoForge 1.20.1 的 userdev 库列表里是 org.spongepowered:mixin:0.8.5，
    // 这个版本不在 Maven Central；NeoForge 仓库又按 group 过滤，只放行 net.neoforged/cpw.mods。
    // 补上 Mixin 官方仓库，否则 1.20.1 的 detached minecraft_classpath 解析不到。
    if (stonecutter.current.version == "1.20.1" && (project.mod.isForge || project.mod.isNeoforge)) {
        repositories.maven("https://repo.spongepowered.org/repository/maven-public/") {
            name = "SpongePowered"
            content { includeGroup("org.spongepowered") }
        }
    }

    // NeoForge 1.20.1（47.x）还没改用 net.neoforged:neoforge 坐标，构件发布在
    // net.neoforged:forge 下（userdev/installer/universal 也是同 artifactId）。
    // Stonecraft 按新坐标给 neoForge 配置加了依赖，Loom 会按这个依赖的坐标去解析
    // userdev，所以必须在 Loom 的 DependencyProvider 读取前把这里登记的坐标整个换掉。
    if (stonecutter.current.version == "1.20.1" && project.mod.isNeoforge) {
        val neoForgeConfiguration = configurations.getByName("neoForge")
        val legacyDependencies =
            neoForgeConfiguration.dependencies
                .filter { it.group == "net.neoforged" && it.name == "neoforge" }
                .toList()
        if (legacyDependencies.isNotEmpty()) {
            neoForgeConfiguration.dependencies.removeAll(legacyDependencies)
            project.dependencies.add(
                "neoForge",
                "net.neoforged:forge:${project.mod.prop("neoforge_version")}",
            )
        }
        // 平台已切到 FORGE，Loom 的 ForgeProvider 只读 `forge` 配置；该配置由 Loom 在
        // afterEvaluate 里注册，这里用匹配钩子等它出现后补依赖，避免提前创建同名配置。
        configurations.matching { it.name == "forge" }.configureEach {
            if (dependencies.none { it.group == "net.neoforged" && it.name == "forge" }) {
                dependencies.add(
                    project.dependencies.create(
                        "net.neoforged:forge:${project.mod.prop("neoforge_version")}",
                    ),
                )
            }
        }
    }

    // Stonecraft 按 MC 版本给的是 Java 21（1.21.1），但生成的 UniFFI 绑定用的是
    // Project Panama FFM，Java 22 才在正式版里可用，所以 1.21.x 统一抬到 22；
    // 26.x 的原版和加载器构件本身就是按 Java 25 编译的，只能跟着用 25。
    val p2pcJavaTarget = if (stonecutter.current.version.startsWith("26.")) 25 else 22

    // maven.neoforged.net 在国内常被 DNS 污染（解析到 199.59.x）直接超时，
    // 官方 CDN 镜像 neoforged.forgecdn.net 提供同路径构件，这里统一改写仓库地址。
    // 必须在配置阶段就注册（configureEach 对之后加入的仓库也生效）：加载器插件会在
    // 自己的 afterEvaluate 里解析 neoForge 依赖，放到我们的 afterEvaluate 里就太晚了。
    repositories.withType<MavenArtifactRepository>().configureEach {
        val base = url.toString()
        if (base.startsWith("https://maven.neoforged.net")) {
            setUrl(
                "https://neoforged.forgecdn.net" +
                    base.removePrefix("https://maven.neoforged.net"),
            )
        }
    }

    afterEvaluate {
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.toVersion(p2pcJavaTarget)
            targetCompatibility = JavaVersion.toVersion(p2pcJavaTarget)
            // 1.21.x 的构建插件默认用 Java 21 工具链，但 FFM 需要 22+：抬到 25。
            // forge 项目在配置阶段可能已经把这个属性 finalize（"languageVersion is final"），
            // 那种情况下只保留 release 目标，编译用 Gradle 自身的 JDK。
            try {
                toolchain.languageVersion.set(JavaLanguageVersion.of(25))
            } catch (error: IllegalStateException) {
                logger.warn("[p2pc] toolchain 已被加载器插件固定，改用 release 目标继续：{}", error.message)
            }
        }
        tasks.withType<JavaCompile>().configureEach {
            options.release.set(p2pcJavaTarget)
        }
    }

    // Java 22/23 上 FFM 受限方法需要显式放开；24+ 只是警告，带上无害。
    tasks.withType<JavaExec>().configureEach {
        jvmArgs("--enable-native-access=ALL-UNNAMED")
    }

    // 1.20.1 与 1.21 的 Forge / NeoForge 自带的 ASM 太旧，读不了 JDK 25 或 Java 22 编译的类文件：
    // - 1.21-forge（Forge 51.0.33）带 ASM 9.7，在 JDK 25 下算帧时读 JDK 核心类（major 69）报
    //   "Unsupported class file major version 69"；
    // - 1.21-neoforge（NeoForge 21.0.167）带 ASM 9.5，扫描我们用 Java 22 编译的类（major 66）报错。
    // 抬到 1.21.1-forge 实际在用、能在 JDK 25 上跑通的 9.9.1。
    // 1.20.1（Forge 47 / NeoForge 47）带的是 ASM 9.5，同样需要抬到 9.9.1。
    if (
        (stonecutter.current.version == "1.21" || stonecutter.current.version == "1.20.1") &&
            (project.mod.isForge || project.mod.isNeoforge)
    ) {
        configurations.configureEach {
            resolutionStrategy.eachDependency {
                if (requested.group == "org.ow2.asm") {
                    useVersion("9.9.1")
                    because("1.21 的 Forge/NeoForge 自带 ASM 太旧，读不了新版本的类文件")
                }
            }
        }
        // Loom 解析 userdev 库后会把它们作为固定版本的 Dependency 放进 forgeDependencies，
        // 而 minecraft_classpath 文件是 Loom 拿这些 Dependency 另建 detachedConfiguration 解析的。
        // detached 配置不吃上面的 resolutionStrategy，所以这里直接改依赖对象自己的版本
        // （同一个对象会被带进 detached 配置，NeoForge 启动时仍会拿到 ASM 9.5）。
        gradle.projectsEvaluated {
            configurations.forEach { configuration ->
                configuration.allDependencies.forEach { dependency ->
                    if (dependency is ExternalDependency && dependency.group == "org.ow2.asm") {
                        dependency.version { require("9.9.1") }
                    }
                }
            }
        }
        // NeoForge 的 -p {modules} 来自 userdev 里写的 modules（9.5），走的是 Loom 内部的
        // DependencyDownloader，同样绕开了上面的 resolutionStrategy；而且它不在 jvmArgs 里，
        // 是某个 jvmArgumentProvider 生成的。启动前把 provider 输出里的 asm-*-9.5.jar 换成
        // forgeRuntimeLibrary 已解析的 9.9.1 同名 jar。
        tasks.withType<JavaExec>().configureEach {
            doFirst {
                val asmArtifacts = setOf("asm", "asm-commons", "asm-tree", "asm-util", "asm-analysis")
                val asm991 = configurations.getByName("forgeRuntimeLibrary").resolve()
                    .filter { file -> asmArtifacts.any { file.name == "$it-9.9.1.jar" } }
                    .associateBy { file -> file.name.removeSuffix("-9.9.1.jar") }
                if (asm991.isNotEmpty()) {
                    val original = jvmArgumentProviders.toList()
                    jvmArgumentProviders.clear()
                    jvmArgumentProviders.add(object : CommandLineArgumentProvider {
                        override fun asArguments(): Iterable<String> =
                            original.flatMap { it.asArguments() }.map { arg ->
                                if (arg.contains("-9.5.jar")) {
                                    arg.split(File.pathSeparator).joinToString(File.pathSeparator) { entry ->
                                        val name = entry.substringAfterLast('\\').substringAfterLast('/')
                                        asm991[name.removeSuffix("-9.5.jar")]?.absolutePath ?: entry
                                    }
                                } else arg
                            }
                    })
                }
            }
        }
    }

    // Forge（LexForge）不读 mods.toml 里的 [[mixins]]（那是新版 NeoForge 的扩展）；
    // NeoForge 1.20.1 还是 FML 47，同样只认 mods.toml、不认 neoforge.mods.toml 里的 mixins 扩展。
    // 打包后靠 jar 清单的 MixinConfigs 属性发现配置，开发运行（runClient 等）靠命令行 --mixin.config。
    // 不补的话 Forge 上所有 Mixin（社交界面、HUD、ScreenAccessor）都不会生效。
    if (
        project.mod.isForge ||
            (project.mod.isNeoforge && stonecutter.current.version == "1.20.1")
    ) {
        tasks.withType<Jar>().configureEach {
            manifest.attributes["MixinConfigs"] = "p2pc.mixins.json"
        }
        tasks.withType<JavaExec>().configureEach {
            args("--mixin.config", "p2pc.mixins.json")
        }
    }

    // 本项目没有单元测试。Stonecraft 默认会往 test 源集里塞 junit-jupiter 和
    // fabric-loader-junit，于是每次 build 都会为了一个空测试源集去解析 Fabric 仓库
    // （maven.fabricmc.net）。网络抖动/被墙时这个仓库会被 Gradle 标记为
    // "Repository Fabric is disabled due to earlier error"，整个 test 配置跟着失败。
    // 既然没有测试，就把这些依赖清空，test 任务会保持 NO-SOURCE。
    configurations.matching { it.name.startsWith("test") }.configureEach {
        withDependencies { clear() }
    }
    tasks.withType<Test>().configureEach { enabled = false }

    // sculk 原生库的平台标识与文件名（与 SculkClient.platformToken() 对应）
    val nativePlatforms =
        mapOf(
            "windows-x86_64" to "sculk_ffi.dll",
            "linux-x86_64" to "libsculk_ffi.so",
            "linux-aarch64" to "libsculk_ffi.so",
            "macos-x86_64" to "libsculk_ffi.dylib",
            "macos-aarch64" to "libsculk_ffi.dylib",
        )
    val preparedNatives = rootProject.file("natives")
    val localNativeTarget = rootProject.file("sculk/sculk-main/target/release")

    // 原生库统一走 processResources：jar 与 dev 运行（runClient 读 build/resources/main）
    // 用同一份资源，避免「jar 里有、dev 找不到」。
    tasks.withType<ProcessResources>().configureEach {
        from(preparedNatives) { into("natives") }

        // mixin 配置里的 compatibilityLevel 记录 mixin 类自身的 class 版本：
        // 1.21.x 用 Java 22 编译，26.x 用 Java 25 编译，这里按节点替换占位符。
        // （Stonecutter 的注释预处理只作用于 Java 源码，资源文件只能走 Gradle 过滤。）
        // Forge 自带的上游 Mixin 0.8.7 最高只认到 JAVA_21（NeoForge/Fabric 用修补版，支持更高），
        // 给 Forge 写 JAVA_22/JAVA_25 会在启动时直接报 CompatibilityLevel 不识别。
        // 1.20.1 的 Forge 47 / NeoForge 47 带的是 Mixin 0.8.5，最高只认到 JAVA_18。
        val mixinJavaLevel = when {
            stonecutter.current.version == "1.20.1" &&
                (project.mod.isForge || project.mod.isNeoforge) -> "JAVA_18"
            project.mod.isForge -> "JAVA_21"
            stonecutter.current.version.startsWith("26.") -> "JAVA_25"
            else -> "JAVA_22"
        }
        filesMatching("p2pc.mixins.json") {
            expand("mixinJavaLevel" to mixinJavaLevel)
        }

        val missingPlatforms = mutableListOf<String>()
        nativePlatforms.forEach { (platform, libraryName) ->
            val staged = preparedNatives.resolve("$platform/$libraryName")
            val local = localNativeTarget.resolve(libraryName)
            if (!staged.exists()) {
                if (local.exists()) {
                    from(local) { into("natives/$platform") }
                } else {
                    missingPlatforms.add(platform)
                }
            }
        }
        doFirst {
            if (missingPlatforms.isNotEmpty()) {
                println("[p2pc] 缺少这些平台的原生库（可接受：CI 会为其他平台补上）：$missingPlatforms")
            }
        }
    }

    // NeoForge 1.20.1（FML 47）会把自己的 mod 文件当资源包加载，缺 pack.mcmeta 时整包资源
    // （语言、贴图）都不生效。Stonecraft 只为 Forge 生成 pack.mcmeta，对 NeoForge 还会在
    // processResources 里 exclude 掉它，所以给这个节点补一份与 Forge 节点相同的元数据。
    if (stonecutter.current.version == "1.20.1" && project.mod.isNeoforge) {
        tasks.withType<ProcessResources>().configureEach {
            doLast {
                val packMeta = destinationDirectory.asFile.get().resolve("pack.mcmeta")
                if (!packMeta.exists()) {
                    val description = project.mod.description.replace("\\", "\\\\").replace("\"", "\\\"")
                    val json =
                        """
                        {
                          "pack": {
                            "pack_format": 15,
                            "description": "$description"
                          }
                        }
                        """.trimIndent() + "\n"
                    packMeta.writeText(json, Charsets.UTF_8)
                }
            }
        }
    }
}

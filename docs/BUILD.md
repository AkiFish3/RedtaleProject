# 构建（BUILD）

> 结论先行：**`gradle build` 现在能在这台机器上跑通，19 秒，全程离线，不依赖 `maven.neoforged.net`。**
> 2026-11-15 Aki 拍板「用镜像源」后实测发现「纯镜像 + ModDevGradle」不可行，改用下面这条路。

## 1. 为什么不能只用镜像

ModDevGradle 需要 `net.neoforged:neoform-runtime`（反编译 + 打补丁那套工具链）。该构件**只在 `maven.neoforged.net` 上**：

| 镜像 | `neoform-runtime-2.0.31.pom` |
|---|---|
| `maven.aliyun.com/repository/public` | 404 |
| `mirrors.cloud.tencent.com/nexus/repository/maven-public` | 404 |
| `repo.huaweicloud.com/repository/maven` | 404 |
| `mirrors.tuna.tsinghua.edu.cn/maven` | 404 |
| `bmclapi2.bangbang93.com/maven` | 404（连 `maven-metadata.xml` 都没有） |
| `maven.neoforged.net`（官方） | 连接超时（DNS 被污染到境外 CDN 段） |

`neoforge` 本体有镜像（bmclapi 302 → 可用），但构建工具链没有。所以「换镜像 + 装 MDG」这条路到此为止——不是配置问题，是构件不存在。

## 2. 实际方案：镜像源 + 服务端 libraries 直编

关键事实：**NeoForge 从 1.20.2 起取消 reobf**。mod jar 里的类就是 Mojang 官方名，运行时不需要重映射。所以「已打补丁的 Minecraft + NeoForge API」+ `javac` 产出的 jar 就是合法产物，MDG 那套只在开发环境（反编译看源码、`runClient`）才有价值。

`build.gradle` 因此变成：

```gradle
dependencies {
    compileOnly files(   // 顺序有意义：server-srg 必须排最前
        ".../net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar",
        ".../net/neoforged/neoforge/21.1.257/neoforge-21.1.257-universal.jar",
        ".../net/neoforged/neoforge/21.1.257/neoforge-21.1.257-server.jar"
    )
    compileOnly fileTree(dir: neoforgeLibs, include: ['**/*.jar'], exclude: [...])  // gson / joml / log4j…
}
```

- `neoforgeLibs` 默认 `E:/server-test/libraries`，在 `gradle.properties` 的 `neoforge_libraries` 改；指向正式服 `E:/server-1.21.1/libraries` 也行。
- `repositories` 保留阿里 / 腾讯 / 华为 / Maven Central，给以后真要引的库型前置（GeckoLib / Curios…）用。
- 旧的 MDG 脚本留在 `build-mdg.gradle.disabled`，等哪天 `neoform-runtime` 有国内镜像或能开代理，再切回去跑 `runServer` / 看反编译源码。

## 3. 实测记录（2026-11-15 11:25）

```
$ gradle build --offline --console=plain
> Task :compileJava
> Task :processResources
> Task :jar
BUILD SUCCESSFUL in 19s
```

产物 `build/libs/redtale_project-0.1.0.jar`（44 KB，22 个 class + 展开过变量的 `META-INF/neoforge.mods.toml`），直接丢进 `E:\server-test\mods` 后 **`Done (2.353s)` 正常启动**，`RedtaleProject` 加载 1 条脚本。

## 4. 何时需要 MDG（记在这，不要重新踩坑）

| 需求 | 现在怎么办 |
|---|---|
| 看 Minecraft / NeoForge 源码 | 反编译 `server-srg.jar`（`D:\redtale-work\decompiled`），或用 IDE 的 `attach sources` |
| `runClient` 调试客户端 | **做不了**，需要 MDG + NFRT。客户端相关验证走「打进整合包直接开游戏」 |
| 引第三方库型前置（GeckoLib 等） | 从正式服 `mods/` 复制 jar 到 `libs/`，`compileOnly fileTree('libs')`；**不要**加 maven 依赖（它们大多不在 Central） |
| 发布正式包 | 就是 `gradle build`，产物即发布包（NeoForge 1.21.1 无需 remap） |

## 5. 已知坑

1. **classpath 顺序**：`libraries` 里有两份 `net.minecraft` 类（`server-srg` 和别处），`server-srg` 必须排最前，否则 javac 报「找不到 overworld()」。
2. **`--offline`**：没有外部依赖时加它能省掉一次仓库探测（不加也能过，只是慢几秒）。
3. **Gradle CLI**：本机没装，用 `D:\redtale-work\tools\gradle-8.8\bin\gradle`。wrapper 也能用（指向腾讯镜像的发行版）。

## 6. 本机（dev，无 `E:`）构建的两个硬前提（R199 实测，逐条有报错原文）

这台 dev 机没有 `E:` 盘，`E:/server-test/libraries`、`E:/server-1.21.1/libraries`、`D:\redtale-work\tools\gradle-8.8` 都不存在。要用 wrapper 在本机出 jar，必须同时满足下面两条，否则各卡在**不同**的报错上：

### 前提 A：`neoforge_libraries` 必须是**服务端** libraries

客户端 `.minecraft/libraries` **不能代偿**。2026-12-21 实测（`D:/minecraft/客户端1.21/.minecraft/libraries`，163 MB，含 `neoforge-21.1.257-client.jar` / `-universal.jar` / `client-1.21.1-…-srg.jar`）能过配置期，但 `compileJava` **55 条错误 / 22 个文件**，全是同一根因：

```
DamageTypeRegistryCommand.java:28: 找不到符号  方法 registryAccess()      位置: MinecraftServer
DatapackDriftCommand.java:28:      找不到符号  方法 getWorldPath(LevelResource)
EnchantRegistryCommand.java:31:    找不到符号  方法 registryAccess()
```

客户端 srg jar 里 `MinecraftServer` 是**裁剪版**，没有 `registryAccess()` / `getWorldPath(LevelResource)`。所以必须有服务端侧 jar：

- `net/minecraft/server/1.21.1-20240808.144430/server-1.21.1-20240808.144430-srg.jar`
- `net/neoforged/neoforge/21.1.257/neoforge-21.1.257-server.jar`（+ 同目录 `-universal.jar`）

**补法**（不联网也能补：从任何已装过的 1.21.1 NeoForge **服务端**整目录拷 `libraries/`）：

```
java -jar neoforge-21.1.257-installer.jar --installServer <目标目录>
# 成功后 <目标目录>/libraries 即上述结构；把 gradle.properties 的 neoforge_libraries 指过去
```

实测本机候选位置全部落空：`04_Server/server-test`（有 mods/config/world，**无** libraries）、`04_Server/redtale-server`（有 libraries 但是 1.20.1 fabric）、`client/rt-test`（只有 mods-manifest.txt）、`03_Assets`（只有素材）。全盘 `find` 无 `*neoforge*server*.jar`。

### 前提 B：JDK 21 toolchain 必须显式给路径

全局 `~/.gradle/gradle.properties` 里钉了 `org.gradle.java.home=…/jdk-17.0.20.1+1`（给别的 1.20.1 项目用，**别动它**），PATH 上的 `java` 是 JDK 25，JDK 21 不在 Gradle 自动探测范围 ⇒ 直接报：

```
Cannot find a Java installation on your machine matching this tasks requirements: {languageVersion=21…}
```

本机 JDK 21 在 `C:/Users/Administrator/.workbuddy/jdks/jdk-21.0.12.1+1`（注意：没有 `-hotspot` 后缀的那个目录才是全的，`…+1-hotspot` 不存在）。加一条参数即可：

```
./gradlew.bat build --offline \
  -Pneoforge_libraries="<含服务端 libraries 的目录>" \
  -Porg.gradle.java.installations.paths="C:/Users/Administrator/.workbuddy/jdks/jdk-21.0.12.1+1"
```

`-D` 传这个属性**无效**（Gradle 8.8 只把它当系统属性），必须 `-P`。

### 结论

两条都满足才出得了 jar。缺 A 记「卡点：缺 server libraries」，缺 B 记「卡点：toolchain 21 未探测」——**不要**改用客户端库去凑，那会得到 55 条假错误，误判成源码坏了。

## 7. dev 机跑校验链的两个环境变量（R199）

`tools/check_all.py` 里有两条尺的原版/前置 jar 默认路径钉死在 `E:` 上（srv 机才有），dev 机每轮会假红 2 条，且**症状看起来像内容缺陷**：

| 尺 | 默认路径 | 假红文案 |
|---|---|---|
| `check_item_models.py` | `E:/client/赤物语N客户端-0.0.1/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar` | `原版 jar 读取失败` → `1 条问题` |
| `check_weapon_attr_ref.py` | `E:/server-test/mods`（只找 `*bettercombat*.jar`） | `BetterCombat jar 未找到` → `1 条问题` |

已改成「默认值不变、可用环境变量覆盖」，srv 机行为零变化：

```bash
export REDTALE_VANILLA_JAR="D:/minecraft/客户端1.21/.minecraft/versions/1.21.1-NeoForge/1.21.1-NeoForge.jar"
export REDTALE_MODS_DIR="D:/minecraft/客户端1.21/.minecraft/versions/1.21.1-NeoForge/mods"
python tools/check_all.py | tail -1   # 期望 逐字：共 93 个脚本 · 跑成 93 · 跳过 0 · 红 0
```

dev 机实测（2026-12-21 23:4x）：两尺各自 `0 条问题`，`check_all` **93/93 红 0**。
不设环境变量时仍会假红 2 条 —— 看到 `红 2` 先看是不是这两条，**别当成源码坏了**。

# 在线下载清单（dev 机用）

> 网络在 srv 机沙箱内不可达，以下为官方入口 / 项目页；slug 可能变更，打不开就用搜索页。
> 版本必须与文件名一致（MC 1.21.1 / NeoForge 21.1.257）。

## 工具链

| 内容 | 下载 | 备注 |
|---|---|---|
| Gradle 8.8 | https://services.gradle.org/distributions/gradle-8.8-bin.zip | 解压到任意目录，`gradle build --offline` 用 |
| NeoForge 21.1.257 installer | https://neoforged.net/download/ （选 21.1.257 installer） | `java -jar neoforge-21.1.257-installer.jar --installServer` 生成 `libraries/` |
| NeoForge Maven 目录 | https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.257/ | 手动补 jar 用 |
| JDK 21 | https://adoptium.net/temurin/releases/?version=21 | `gradle`/客户端都要 |
| 官方启动器 | https://launchermeta.mojang.com/mc/launcher/launcher.jar | 装 1.21.1 原版 assets/libraries/versions，供 rt-test Junction 复用 |

## 模组（19 个，server/client 共用；客户端多 SimplyTooltips）

| 文件名 | 来源 | 项目页 / 搜索 |
|---|---|---|
| `TerraBlender-neoforge-1.21.1-4.1.0.8.jar` | server+client | https://modrinth.com/mod/terrablender |
| `[冒险]bettercombat-neoforge-2.4.0+1.21.1.jar` | server+client | https://modrinth.com/mod/bettercombat |
| `[冒险]simplyswords-neoforge-1.70.2-1.21.1.jar` | server+client | https://modrinth.com/mod/simply-swords |
| `[农业]FarmersDelight-1.21.1-1.3.4.jar` | server+client | https://modrinth.com/mod/farmers-delight |
| `[前置]GlitchCore-neoforge-1.21.1-2.1.0.2.jar` | server+client | https://modrinth.com/mod/glitchcore |
| `[前置]SimplyTooltips-neoforge-0.1.5.jar` | client | https://www.curseforge.com/minecraft/mc-mods/search?search=simply%20tooltips |
| `[前置]architectury-13.0.11-neoforge.jar` | server+client | https://modrinth.com/mod/architectury-api |
| `[前置]cloth-config-15.0.140-neoforge.jar` | server+client | https://modrinth.com/mod/cloth-config |
| `[前置]curios-neoforge-9.5.1+1.21.1.jar` | server+client | https://modrinth.com/mod/curios |
| `[前置]fzzy_config-0.7.7+1.21+neoforge.jar` | server+client | https://modrinth.com/mod/fzzy-config |
| `[前置]geckolib-neoforge-1.21.1-4.9.3.jar` | server+client | https://modrinth.com/mod/geckolib |
| `[前置]kotlinforforge-5.11.0-all.jar` | server+client | https://www.curseforge.com/minecraft/mc-mods/search?search=kotlin%20for%20forge |
| `[前置]player-animation-lib-forge-2.0.4+1.21.1.jar` | server+client | https://modrinth.com/mod/player-animation-lib |
| `[前置]resourcefullib-neoforge-1.21-3.0.12.jar` | server+client | https://modrinth.com/mod/resourcefullib |
| `attributefix-neoforge-1.21.1-21.1.3.jar` | server+client | https://modrinth.com/mod/attributefix |
| `azurelib-neo-1.21.1-3.1.19.jar` | server+client | https://modrinth.com/mod/azurelib |
| `bookshelf-neoforge-1.21.1-21.1.81.jar` | server+client | https://modrinth.com/mod/bookshelf |
| `farmersrespite-1.21.1-3.0.1.jar` | server+client | https://modrinth.com/mod/farmers-respite |
| `prickle-neoforge-1.21.1-21.1.11.jar` | server+client | https://modrinth.com/mod/prickle |

## 低优先级（反编译对照，非构建必需，不随包）

- EcoEnchants 2026.46 / MMOCore 1.13 / MMOItems 6.10 / MMOInventory 1.9 / MythicLib 1.7 / MythicMobs 5.14.0 — SpigotMC / 作者官网。
- 本包只含 `dev-handoff/` 下文本与小配置；`libraries/`(177M)、`mods/`(53M)、`ops` 历史(1.2G)、`redtale-work`(324M) 均不上传，按上表重建。

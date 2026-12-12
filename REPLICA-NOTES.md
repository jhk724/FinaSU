# FinaSU Open — 去授权复刻说明（REPLICA-NOTES）

本目录是 **[FinaSU](https://github.com/LyraVoid/FinaSU) v1.8.2（commit `0383600a527a`）** 的复刻源码，
与原版的唯一区别是**彻底移除在线商店令牌 + APK 签名钉扎（即"卡密/授权"那套）**。
其余代码（UI、主题系统、FolkZygisk / Folk Mount / NoMount / Sui、模块与插件管理、su 授权、动态管理器、
Magica 通道、WebUI）与上游逐字一致。

上游许可：**GPL-3.0**（见 `LICENSE`）。本复刻同样以 GPL-3.0 发布，保留原作者署名。

## 改了什么

| # | 文件 | 改动 |
| --- | --- | --- |
| 1 | `manager/app/src/main/cpp/security.cc` | **删除**。原文件在 JNI 里实现 `nativeGetApiToken()`：包名必须等于编译期 `APP_PACKAGE_NAME`、当前签名证书 SHA-256 必须等于 `APP_SIGNATURE_HASH`，否则返回空串（商店降级）。 |
| 2 | `manager/app/src/main/cpp/CMakeLists.txt` | `add_library(kernelsu ...)` 移除 `security.cc`。 |
| 3 | `manager/app/build.gradle.kts` | 删除 `manager/auth.properties` 读取与 `-DAPI_TOKEN` / `-DAPP_SIGNATURE_HASH` / `-DAPP_PACKAGE_NAME` 注入；删除随之无用的 `java.io.FileInputStream` / `java.util.Properties` import。 |
| 4 | `manager/app/src/main/java/me/weishu/kernelsu/Natives.kt` | 删除 `external fun nativeGetApiToken`；`getApiToken(context)` 改为返回 `""` 的普通函数（所有调用点无需改动）。 |
| 5 | `ui/viewmodel/ThemeStoreViewModel.kt` | `buildThemesUrl()` 在令牌为空时不再拼接 `?token=`。 |
| 6 | `ui/viewmodel/ApiMarketplaceViewModel.kt` | 同上（`/api/banners`）。 |
| 7 | `data/modulestore/OfficialStoreSource.kt` | `token` 仅在非空时追加为查询参数。 |
| 8 | `data/pluginstore/PluginStoreSource.kt` | 同上。 |
| 9 | `manager/build.gradle.kts` | 版本号不再调用 `git rev-list --count` / `git describe`（无 git 的构建机会直接失败），改为 `-PKSU_VERSION_CODE` / `-PKSU_VERSION_NAME`，缺省 `30000` / `open-1.0`。 |
| 10 | `manager/settings.gradle.kts` | 依赖仓库镜像前置（阿里云 → dl.google.com → 官方源 → jitpack），便于国内/离线复现。 |
| 11 | `manager/app/src/main/cpp/uapi/*.h` | 上游此处是指向仓库根 `uapi/` 的符号链接；tarball/ZIP 导出会丢失链接，这里实体化为同一批头文件。 |
| 12 | `manager/app/src/main/jniLibs/<abi>/libksud.so` | 取自原版 APK 的同版本 Rust `ksud` 预编译产物（本地无 Rust 交叉工具链，且要求二进制一致）。 |
| 13 | `data/sui/SuiPermissionHost.kt` | 常量 `PACKAGE_NAME = "me.yuki.fina"` 改为 `BuildConfig.APPLICATION_ID`。否则换包名构建后，Sui（Shizuku API）权限请求仍会声明成原包名。 |

> `manager/local.properties` 已从仓库中删除（它本身在上游 `.gitignore` 里）。本地构建请设
> `ANDROID_HOME` / `ANDROID_SDK_ROOT` 指向 SDK；不要手写 `local.properties`，否则 lint 会在
> `PropertyEscape` 上报 error（Windows 路径里的 `:` 需要转义）。

## 本地自检与 CI 的对齐

CI（`.github/workflows/build-manager.yml`）跑的是 `clean testDebugUnitTest lintDebug assembleRelease`，
本地用同样两条命令可以预检：

```bash
gradle :app:testDebugUnitTest :app:lintDebug
```

- `lintDebug`：**能过**（已实测，`BUILD SUCCESSFUL`）。
- `testDebugUnitTest`：在 **Windows** 上会有 4 个失败（`SurfaceImageFilesTest` ×2、`GalleryCatalogTest` ×2），
  原因是 `File.renameTo()` 在 Windows 上无法覆盖已存在的目标文件（`SurfaceImageFiles.kt:17`、`gallery/GalleryCache.kt:73`），
  Linux 的 `rename(2)` 可以直接覆盖。CI 跑的是 `ubuntu-latest`，所以这 4 个用例在流水线里是绿的，
  与本次去授权改动无关（改动清单不包含 `wallpaper/`）。

## 与原版的行为差异

| 场景 | 原版 | 本复刻 |
| --- | --- | --- |
| 商店请求 | 总是带 `?token=<令牌>`；重打包时令牌为空 | 不带 token 参数，匿名请求 |
| 重打包检测 | 有（签名 SHA-256 钉扎，不匹配即清空令牌） | **无** |
| 模块/插件/主题商店 | 有令牌可拿付费内容（服务端判定） | 仅公开内容（**不伪造令牌，也不绕服务端鉴权**） |
| 其它所有功能 | — | 完全一致 |

## 构建

```bash
cd manager
gradle :app:assembleRelease \
  -PKEYSTORE_FILE=/abs/path/finasu-open.jks -PKEYSTORE_PASSWORD=****** \
  -PKEY_ALIAS=finasu -PKEY_PASSWORD=****** \
  -PKSU_VERSION_NAME=v1.8.2 -PKSU_VERSION_CODE=33244
```

要求：JDK 21、Gradle 9.7.1、`platforms;android-37.2`、`build-tools;37.0.0`、`ndk;29.0.14206865`、`cmake;3.31.6`。

### 构建变体

| 变体 | 额外参数 | 产物包名 | 说明 |
| --- | --- | --- | --- |
| 直接替换原版 | （不传） | `me.yuki.fina` | 与官方版同包名，**必须先卸载官方版**（签名不同） |
| 与官方版共存 | `-PKSU_PACKAGE_NAME=me.yuki.fina.open` | `me.yuki.fina.open` | 桌面出现第二个 FinaSU，数据互不影响；`taskAffinity` / `FileProvider` / `androidx-startup` 授权名都随 `${applicationId}` 自动改 |
| 换显示名 | `-PKSU_NAME="FinaSU Open"` | 同上 | 只改桌面名称，便于区分两个图标 |

> ⚠️ 内核侧认管理器是**按签名证书**匹配（`kernel/manager/apk_sign.c` 里编译进内核的 `EXPECTED_HASH`），
> 改包名不影响这个判定，也**不解决**它：自签名的管理器只有在内核用同一张证书构建时才会被识别为管理器。
> 想让自签名版真正拿到 root 管理界面，需要用 `./build.sh lkm` 配合 `manager/keystore.properties` 用同一 keystore 重编内核模块。

# AISubtitleCore

[DualTube](https://github.com/GwenMaxineStacy/DualTube) 电视端和触屏端共用的 Android 字幕源码和测试。组件读取已有字幕，支持 AI 断句、上下文翻译、术语表、磁盘缓存、分页显示和 SRT 导出。翻译使用用户配置的服务。

## 接入方式

DualTube 将本仓库固定在 `core` 子模块中。在 DualTube 根目录运行 `git submodule update --init --recursive` 获取锁定版本。宿主的 `common` 模块通过 `core.gradle` 编译源码和测试，网络模块另行引入 `network`。复用时需要接入宿主播放器、网络和界面接口。仓库还包含 DualTube 共用的音频策略与应用更新代码，移植到其他应用时需单独核对更新源和包名。

## 联合开发

当两个仓库位于同一父目录时，可在以下命令中追加 `-PsubtitleCoreDir=../../AISubtitleCore` 测试本地开发版本。先推送组件提交，再在 DualTube 中更新 `core` 指针。

在 DualTube 根目录分别使用 JDK 17 和 JDK 21 运行电视端与触屏端测试。

```sh
(cd tv && ./gradlew clean :common:testStbetaDebugUnitTest --tests "*captions.*")
(cd mobile && ./gradlew clean :common:testDebugUnitTest --tests "*captions.*")
```

以 Read Frog `644251777889cc420af61805ca099463427df293` 的字幕行为为对照，使用独立的 Android 实现。未完成的测试不能作为行为等价的证据。

# AISubtitleCore

## 许可

Copyright (C) 2026 GwenMaxineStacy

本仓库的原创代码（包括字幕引擎、网络模块、测试和构建脚本）采用
[GNU AGPL 第 3 版，仅此版本](LICENSE)（`AGPL-3.0-only`），按许可条款提供，不作担保。
DualTube 与 J2V8 6.2.1 的组合适用[第 7 条有限附加许可](ADDITIONAL-PERMISSIONS.md)。
例外仅允许 J2V8 保留自身许可，没有授予闭源分发字幕核心或受 AGPL 覆盖的组合应用的权利。

将本项目源码编入应用，形成受 AGPL 覆盖的整体并对外分发时，请按第 5、6 条
许可该整体并提供对应源码。修改版支持用户通过网络远程交互时，请按第 13 条向这些用户提供对应源码。
真正独立的程序不会仅因与核心一起打包就自动适用 AGPL。转发核心二进制本身仍须遵守第 6 条。

## 功能

[DualTube](https://github.com/GwenMaxineStacy/DualTube) 电视端和触屏端共用的 Android 字幕源码和测试。组件读取已有字幕，支持 AI 断句、上下文翻译、术语表、磁盘缓存、分页显示和 SRT 导出。翻译使用用户配置的服务。

## 断句时间轴

宿主应保留原始字幕片段的起止时间（毫秒）。当前片段开始时间与上一片段结束时间相差超过 1000 毫秒时，组件强制分组。恰好 1000 毫秒时允许按语义合并。同一批次的各组一起发给 AI，输入为二维数组，每个片段包含开始时间 `s`、结束时间 `e` 和原文 `t`。

组件逐组校验 AI 返回和缓存命中的字幕，拒绝跨组、侵入停顿或在组间移动原文的结果。校验失败时使用原始时间轴本地断句。若上游已将多句话合成一个片段且没有内部时间戳，组件无法可靠判断片段内的停顿。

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

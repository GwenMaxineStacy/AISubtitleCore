# AISubtitleCore

NewTube 与 SmartTube 共用的 Android 字幕源码和测试。由宿主的 `common` 模块编译，使用宿主提供的播放器、网络和界面接口。仅使用用户自行配置的 AI 接口，不包含服务凭据。

两个宿主都使用 `git submodule update --init --recursive` 获取锁定版本。开发时可传 `-PsubtitleCoreDir=../AISubtitleCore` 指向同级工作树。日常构建使用仓库内的子模块。

在 NewTube 运行 `gradlew :common:testDebugUnitTest --tests "*captions.*"`，在 SmartTube 运行 `gradlew :common:testStbetaDebugUnitTest --tests "*captions.*"`。

以 Read Frog `644251777889cc420af61805ca099463427df293` 的字幕行为为对照，使用独立的 Android 实现。未完成的测试不能作为行为等价的证据。

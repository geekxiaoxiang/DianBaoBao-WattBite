# 电饱饱 / DianBaoBao 0.6.0

交互式Android电池小组件与横屏充电待机工具。原生Java、简中/繁中/英文、无广告，无产品联网权限。本快照用于GitHub整理和团队iOS开发交接。

**接手先读：[交接导航](handoff-docs/README.md) → [iOS移植说明](handoff-docs/IOS_HANDOFF.md)。** 本包没有已完成的iOS客户端；iOS公开API不能原样读取Android版所有电池参数。

## 目录

- `app/`：完整Android源码、资源和清单。
- `tests/`、`qa/`：计算及原生布局/行为测试源码；测试依赖需另行恢复。
- `tools/`：语言资源、交付打包与完整性检查。
- `handoff-docs/`：功能、架构、iOS能力矩阵、构建、待办、语言JSON与设计约定。
- `screenshots/v0.6.0/`：最新原生界面预览，使用QA示例读数，不是真机测量证据。
- `ANDROID_REFERENCE.md`：原项目README原文；根部各版本记录保留历史范围。
- `audit/`：0.5.0历史审查报告，不是最新版本的全量安全认证。
- `PACKAGE-MANIFEST.json`：本交付逐文件SHA-256及来源映射。

本包为GitHub源码版，不包含APK及历史大图。使用Team交接包或项目所有者发布的Release取得APK。

## 当前功能

电量环、电池电压/净电流/净功率/温度、协议优先/10与25W分档、横向约4×2原生交互组件、持续监测与提醒、玻璃二级菜单、数字/指针钟及夜间待机。采集取决于设备公开数据，功率不是充电器铭牌值；提醒不会切断充电。

0.6.0的“前台横屏自动进入”需要电饱饱主界面可见、接电并已横屏；系统屏保需用户在系统设置选用。不是任意App后台自动弹出，也不是硬件AOD。

## 预览

![横屏充电待机预览](screenshots/v0.6.0/standby-digital-zh-native-preview.png)

## 验证与构建

```sh
python tools/verify-package.py
python qa/check-localization.py
```

Android构建和依赖准备见[构建说明](handoff-docs/BUILD_AND_VERIFY.md)。签名私钥、密码、SDK/JDK、构建缓存均不随包提供；新机签名不同，不能直接覆盖旧签名安装。详细问题见[已知问题](handoff-docs/KNOWN_ISSUES.md)。

许可证尚未由所有者选定，本次没有擅自授予开源许可。上传仓库和公开范围由所有者自行决定。

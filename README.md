# 电饱饱 / DianBaoBao 0.6.0

交互式Android电池充电功率监测小组件与横屏充电待机工具。监测电流、电压、功率、电池温度、电荷数等。
原生Java、简中/繁中/英文、无广告，无产品联网权限。实测耗电量约0.1%。

电饱饱更新说明
本次改动：
1. 小组件节流定时刷新（不监听解锁、不新增任何权限）
未充电亮屏 5 分钟、充电亮屏 2 分钟刷新一次；息屏时跳过重绘、不唤醒 CPU。
15 分钟兜底，防止进程被系统回收后断链（息屏时同样跳过重绘）。

2. 插拔电源自动在 2 分钟 / 5 分钟间切换，删除全部小组件时自动取消定时。

3. 修复之前系统底层对桌面小组件半小时刷新甚至一直不刷新数据的问题。配合手动刷新按钮。如有需要实时监听数据，可在APP中打开“开启持续监测”功能。
## 预览
<p align="center">
  <img width="23.5%" src="https://github.com/user-attachments/assets/36b836da-0eab-4b13-9fda-6a0297801b3e" />
  <img width="23.5%" src="https://github.com/user-attachments/assets/da85af69-264d-4c57-8d9c-879a2a701a6a" />
  <img width="23.5%" src="https://github.com/user-attachments/assets/43f72d38-ccc0-45be-81cb-cbac28111e40" />
  <img width="23.5%" src="https://github.com/user-attachments/assets/f0946a8f-11a4-4660-a864-7aec8af3bb64" />
  <br />
  <img width="23.5%" src="https://github.com/user-attachments/assets/85ee4cd3-ee77-41d2-8b90-0d5ae8d346d6" />
  <img width="23.5%" src="https://github.com/user-attachments/assets/7501a022-dc51-48f8-9bdd-fed91b6369ed" />
  <img width="23.5%" src="https://github.com/user-attachments/assets/e1d76aca-d596-49e7-81f7-87442b3289d3" />
</p>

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

电量环、电池电压/净电流/净功率/温度、协议优先/10与25W分档、横向约4×2原生交互组件、持续监测与提醒、玻璃二级菜单、数字/指针钟及夜间待机。
采集取决于设备公开数据，读取硬件向系统汇报的真实数据，功率不是充电器铭牌值；提醒不会切断充电。

0.6.0的“前台横屏自动进入”需要电饱饱主界面可见、接电并已横屏；系统屏保需用户在系统设置选用。不是任意App后台自动弹出，也不是硬件AOD。

## 验证与构建

```sh
python tools/verify-package.py
python qa/check-localization.py
```

签名私钥、密码、SDK/JDK、构建缓存均不随包提供；新机签名不同，不能直接覆盖旧签名安装。

许可证尚未由所有者选定，本次没有擅自授予开源许可。上传仓库和公开范围由所有者自行决定。

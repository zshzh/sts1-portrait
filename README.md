# STS1 Portrait · 杀戮尖塔 1 竖屏方案

让《杀戮尖塔》第一代以原生纵向画布游玩。项目由 **STS1 Portrait MOD** 和 **Slay the Amethyst Plus** 两部分组成。MOD 负责重排游戏内界面，Plus 提供 Android 的竖屏渲染表面和触控映射。

| 组件 | 版本 | 获取 |
| --- | --- | --- |
| STS1 Portrait | `0.9.0-preview.76` | [下载 JAR](https://github.com/zshzh/sts1-portrait/releases/download/v0.9.0-preview.76/STS1Portrait-0.9.0-preview.76.jar) · [源码](./mod) |
| Slay the Amethyst Plus | `1.6.7-plus.5` | [源码补丁与构建步骤](./launcher/README.md) |

## Android · Amethyst Plus

1. 安装 Slay the Amethyst Plus。首次使用时，在启动器导入自己 Steam 版《杀戮尖塔》的 `desktop-1.0.jar`，并按启动器提示下载运行资源。
2. 在启动器「模组」页导入并启用 STS1 Portrait。确认 ModTheSpire 和 BaseMod 已就绪。若已有同名旧版，更新该条目，避免同时加载两份。
3. 打开「设置 → 画面与分辨率」，选择「铺满全屏（竖屏）」并保存。
4. 返回首页，以「模组」模式启动游戏。分辨率改动在下次启动生效。若画面吃力，可调低渲染分辨率滑块。

## Windows · Steam

1. 安装 [ModTheSpire](https://steamcommunity.com/sharedfiles/filedetails/?id=1605060445) 和 [BaseMod](https://steamcommunity.com/sharedfiles/filedetails/?id=1605833019)。将新版 JAR 放入游戏安装目录的 `mods/`。如果已订阅 [STS1 Portrait 创意工坊版](https://steamcommunity.com/sharedfiles/filedetails/?id=3842363554)，在加载器里只启用一个版本。
2. 在 Steam 选择 **Play with Mods**，勾选 BaseMod 和 STS1 Portrait。
3. Windows 未手动设置时，启动时跟随显示器方向。可在「Mods → STS1 Portrait → Config」打开或关闭「自适应竖屏」，重启后优先使用手动选择。

JoyDeck / DroidDeck 需要向游戏提供高度大于宽度的虚拟显示器才能自动识别竖屏。真机兼容性待验证。

## 当前版本

- 适配可选模组 Auto Spire 的竖屏战斗控制栏，支持独立调整速度和启停自动战斗。

- 适配 Quick Restart 和 Quick Restart Modified，修复竖屏设置页快速 SL 的按钮布局与轻触响应。

- 手牌先填上排，第六张起居中排在下排，拖拽出牌判定随之调整。

- 修复竖屏战斗中小体型敌人的血条宽度不同步和血量数字视觉偏移。

- 修复竖屏敌人详情的意图和状态小标题压住正文的问题，并调整段落间距。

- 重做竖屏游戏设置、操作设置和确认弹窗，修复六火亡魂及商店补货后的显示问题。

- 重做竖屏胜负结算和解锁页面，调整涅奥与房间事件中的角色站位，修复结算后奖励和选牌界面缩小的问题。

- 战斗布局适配较短的竖屏。进阶图标移至顶栏第一行，地图计时等附加信息按需展开第三行。

- 提高竖屏事件、战斗详情和 Boss 遗物说明的文字清晰度。重排「对对碰」卡牌，更新 Boss 遗物选择界面。

- 重做竖屏事件对话框，改善中文断行与长正文滚动。修正钥匙获取动画落点，并减少取消拖牌时误触结束回合。

- 重做竖屏主菜单和角色选择。双排手牌先填下排，修正充能球顺序、第一幕火把特效和第四幕敌人贴图。

- 竖屏布局覆盖手牌、敌人、状态、药水、地图和奖励等界面。
- 拉开同排敌人和底栏控件的距离。头像、药水栏和手牌留出侧边空间，单排和双排手牌均保留牌间距。
- 拖动需要指定敌人的卡牌时，可以直接对准敌人贴图。
- 故障机器人的充能球与空槽在血条上方左对齐，超过五槽时分两排。头像框与血条、充能球之间留有间隙。
- 竖屏地图上的强化精英火焰随节点同步缩放。
- 启动器基于紫水晶 `v1.6.7`。保留了显示区域调整和独立渲染倍率。启动器构建通过 62 项聚焦单元测试，MOD 在隔离桌面完成 1440×3120 和 1440×3200 的布局核验。手机上的完整安装和触控回归待补充。

[构建 MOD](./mod/README.md) · [构建 Plus 和检查上游更新](./launcher/README.md)

此项目是独立的社区改版。游戏本体由玩家自行提供。Plus 的上游源码和第三方组件归属见 [SlayTheAmethystModded](https://github.com/ModinMobileSTS/SlayTheAmethystModded) 与 [上游组件许可](https://github.com/ModinMobileSTS/SlayTheAmethystModded/blob/v1.6.7/THIRD_PARTY_LICENSES.md)。

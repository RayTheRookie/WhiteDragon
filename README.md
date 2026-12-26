<div align="center">
<img src="windows/assets/pet_icon.png" width="128" alt="小白龙">
<h1>GPT 小白龙 · WhiteDragon</h1>
<p>一只会在你桌面上生活、散步、读书，还拥有自己小镇的 Q 版龙娘。</p>
<p><b>Windows · Android · 4.14.20</b></p>
<p><a href="../../releases/latest">下载 / Download</a></p>
</div>

![小白龙的小镇](windows/assets/town_map.webp)

## 小白龙能做什么？

- **桌面互动**：拖动、摸头、休息、散步、学习、锻炼；Windows 感知窗口与图标，Android 支持可选倾斜感应。
- **养成**：好感、知识、健康、饱食度等属性，Free → Go → Plus → Pro 的游戏内成长。
- **童话小镇**：超市、背包、工作台、银行、游乐场、彩票亭和祈愿寺。Tokens 是纯游戏内虚拟货币，不可兑换现金；档位与真实 ChatGPT 订阅无关。
- **小游戏**：桌面冰球、五子棋、滑雪、跳绳、飞翔小龙、跳一跳、拯救小龙、三消、龙了个龙、合成、马里龙、愤怒的小龙等。
- **可选 LLM**：配置自己的 API，可进行角色聊天、视觉事件文字记忆、分层上下文摘要以及受控游戏操作，例如学习或出售背包物品。没有 API 也能正常养成、玩游戏。
- **个性化**：气泡、字体、表情、动画与桌面透明度。保留完整双端运行资源。

## 安装

前往 [Releases](../../releases/latest)，选择对应平台。

- Windows x64：完整 ZIP 解压到独立目录，运行 `WhiteDragon.exe`。无需单独安装 Java。升级前先退出旧版并备份存档。
- Android 8.0+：下载 APK 并安装，根据需要开启悬浮窗等权限。APK 是正式签名版本。

LLM 与屏幕/窗口读取功能需要玩家自行配置并授权；API 费用和数据处理取决于所选服务。关闭相关功能即可离线养成。所有赌场和彩票均为游戏内模拟玩法。

## 源码与本地构建

本仓库是 4.14.20 的独立公开快照，包含双端代码、运行美术、字体、测试与构建脚本。个人存档、密钥、签名材料、私人开发日志及原始参考图不公开。

| 目录 | 内容 |
| --- | --- |
| `android/` | 原生 Android Java、资源、测试 |
| `windows/` | Java/Swing 桌宠、Windows 平台适配、资源、测试 |

**Windows**：使用 Git Bash/兼容 Bash 环境、JDK 21、Python 3 与 Pillow。进入 `windows/`，执行 `bash fetch-dependencies.sh`、`bash build.sh`，得到 `dragon.jar`。完整发行包的 Windows launcher 和 runtime 可用于运行，或按 `platform/WhiteDragonLauncher.cs` 自行编译 launcher。构建后可运行 `bash verify-menu.sh`。

**Android**：在 Linux/WSL 中准备 JDK、curl、unzip、zip 和 Android SDK。可执行 `bash fetch-toolchain.sh` 获取匹配 SDK 与编译器，随后 `bash build.sh preview` 生成独立测试签名 APK；`bash build.sh unsigned` 生成未签名包。`bash test.sh` 运行单元测试。正式签名私钥不随仓库分发，自行编译的预览包与正式包使用不同签名/包名。

## 说明

由一名工科研究生与 AI 协作开发的个人项目，并非 OpenAI 或其他模型厂商的官方产品。模型品牌标识归各自权利人所有。字体等第三方资源的许可和来源见 `THIRD_PARTY_NOTICES.md`。公开可读不表示授予整个项目通用开源许可证；第三方资源依其原许可证使用。

欢迎体验小白龙，也欢迎在 Issues 分享遇到的问题和建议。

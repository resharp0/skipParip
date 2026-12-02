# SkipParip

[English](README.md)

LSPosed 模块，用于绕过 **Google Play / PairIP 授权拦截**（例如旁加载安装导致的授权失败弹窗）与 **RootBeer** root 检测干扰，便于在受控场景下继续调试与测试应用流程。
可跳过 “Get this app from Play” 拦截弹窗。

## 使用

- 需要通过 **LSPosed** 安装并启用本模块。
- 在 LSPosed 中手动勾选目标应用（默认不勾选任何应用）。
- 启用后强制停止并重启目标应用。

## 构建

本仓库已配置 **GitHub Actions** 自动构建：Fork 本仓库后，在 Actions 页面启用并运行 workflow，即可下载构建产物（Debug APK）。

## More Customize

[![Telegram](https://img.shields.io/badge/Telegram-2AABEE?style=flat&logo=telegram&logoColor=white)](https://t.me/NullPoint233)

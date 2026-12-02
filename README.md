# SkipParip

[中文](README-cn.md)

An LSPosed module that bypasses **Google Play / PairIP authorization interception** (e.g., authorization failure popups caused by sideloaded installation) and **RootBeer root-detection interference**, for debugging and testing app flows in controlled scenarios.
It specifically skips the "Get this app from Play" interception popup.

## Usage

- Requires **LSPosed** to install and enable this module.
- Manually select the target app in LSPosed scope (no apps are selected by default).
- Force-stop and restart the target app after enabling.

## Build

This repository includes **GitHub Actions** automated builds. After forking this repository, enable and run the workflow in the Actions page to download the build artifact (Debug APK).

## More Customize

[![Telegram](https://img.shields.io/badge/Telegram-2AABEE?style=flat&logo=telegram&logoColor=white)](https://t.me/NullPoint233)

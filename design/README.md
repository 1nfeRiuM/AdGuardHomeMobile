# UI sources

The app compiles this subset through the main Android source set. No GitHub Packages credentials are needed.

* [tribalfs/oneui-design](https://github.com/tribalfs/oneui-design/tree/8c9984d3ad01ae7cbfd4002856809716965aebfa) (One UI 9, MIT). Separator.kt uses local resources and the platform TextView style in place of SESL AppCompat. The search vector and selected dimensions are from lib/src/main/res. The subheader minimum is defined locally. Compose implements the card and Pillar tab layouts using those dimensions.
* [compose-miuix-ui/miuix](https://github.com/compose-miuix-ui/miuix/tree/7065441b2916db1bf0e26b648179a890fda80fbf) (Apache-2.0). MiuixEasing.kt uses two times PI for Kotlin 2.1 compatibility. AppNavigation adapts NavTransitions.MiuixDefault to Navigation Compose. The dock uses GlassNavigationBar indicator opacity presets and GlassMotion spring parameters. Backdrop rendering uses Compose graphics layers and Android blur on API 31+, with a nearly opaque surface on older devices.

Upstream licenses are included in this directory.

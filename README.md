# LoveanyJ

コード中の文字列リテラルから、プロジェクト内の設定ファイル（XML / `.properties`）を対象としたコード補完と定義元ナビゲーションを提供する IntelliJ Platform プラグインです。

## 配布・GitHub Pages

ビルド・検証済みのプラグイン配布物およびカスタムプラグインリポジトリ（`updatePlugins.xml`）は GitHub Pages で公開しています。

- **トップページ:** [https://tatoo2018.github.io/loveanyJ/](https://tatoo2018.github.io/loveanyJ/)
- **`main` ブランチ配布ページ:** [https://tatoo2018.github.io/loveanyJ/main/](https://tatoo2018.github.io/loveanyJ/main/)（リポジトリ XML: `https://tatoo2018.github.io/loveanyJ/main/updatePlugins.xml`）
- **`develop` ブランチ配布ページ:** [https://tatoo2018.github.io/loveanyJ/develop/](https://tatoo2018.github.io/loveanyJ/develop/)（リポジトリ XML: `https://tatoo2018.github.io/loveanyJ/develop/updatePlugins.xml`）

IntelliJ IDEA の **Settings / Preferences > Plugins > ⚙ > Manage Plugin Repositories...** に上記 `updatePlugins.xml` の URL を登録すると、カスタムリポジトリからインストール・更新できます。

## 主な機能

- **XML 補完・ナビゲーション（XPath）：** パス正規表現と XPath 式のグループを指定し、対象 XML の属性値・タグ・テキストを補完候補として提示し、定義元要素へジャンプします。
- **Properties 補完・ナビゲーション：** 対象 `.properties` ファイルのパス正規表現、検索対象（`KEY` / `VALUE` / `BOTH`）、マッチ方式（`PREFIX` / `CONTAINS`）を指定してキー・値を補完・参照します。
- **タブ付き設定画面（`LoveanyJConfigurable`）：** General / XML / Properties 各タブで対象ルールや検索方式を設定でき、多言語リソース（`LoveanyJBundle`）にも対応しています。

## 設定項目（`LoveanyJSettingsState`）

設定画面（**Settings / Preferences > Tools > LoveanyJ** ※実際の表示名に合わせて調整）から以下を構成できます。

- **General タブ：** プラグイン概要・機能案内・クイックスタートの確認
- **XML タブ：**
  - XML 補完・ナビゲーションの有効/無効
  - 補完マッチ方式（`PREFIX` / `CONTAINS`）
  - パス正規表現と XPath 式のグループ（`XmlPathXpathGroup`）
- **Properties タブ：**
  - Properties 補完・ナビゲーションの有効/無効
  - 補完マッチ方式（`PREFIX` / `CONTAINS`）
  - 検索対象（`KEY` / `VALUE` / `BOTH`）
  - 対象ファイルパス正規表現（`targetPropertiesPathRegexes`）

## プロジェクト構成

```text
.
├── src/main/kotlin/com/jhappy/loveanyJ/
│   ├── completion/     # 補完コントリビュータ・プレフィックスマッチャ・リファレンス解決
│   ├── properties/     # .properties 検索・解決ロジック（PropertiesLookup）
│   ├── settings/       # 設定状態・Configurable・メッセージバンドル連携
│   └── xml/            # XPath 評価・DOM/PSI 解決ロジック（XmlLookup）
├── src/main/resources/
│   ├── META-INF/       # plugin.xml / pluginIcon.svg
│   ├── icons/          # プラグイン・ファイル種別アイコン
│   └── messages/       # LoveanyJBundle.properties（ja / zh_CN 含む）
├── build.gradle.kts
└── settings.gradle.kts

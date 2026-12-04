# loveanyJ - GitHub Pages Distribution Branch

このブランチ（`gh-pages`）は、IntelliJ IDEA プラグイン **loveanyJ** の配布物およびカスタムプラグインリポジトリ（`updatePlugins.xml`）を GitHub Pages で配信するための公開用ブランチです。

## 公開 URL・導線

- **トップページ（`index.html`）:** [https://tatoo2018.github.io/loveanyJ/](https://tatoo2018.github.io/loveanyJ/)
- **main ブランチ ページ:** [https://tatoo2018.github.io/loveanyJ/main/](https://tatoo2018.github.io/loveanyJ/main/)（リポジトリ XML: `https://tatoo2018.github.io/loveanyJ/main/updatePlugins.xml`）
- **develop ブランチ ページ:** [https://tatoo2018.github.io/loveanyJ/develop/](https://tatoo2018.github.io/loveanyJ/develop/)（リポジトリ XML: `https://tatoo2018.github.io/loveanyJ/develop/updatePlugins.xml`）

## ディレクトリ構成

```text
.
├── index.html                 # トップ案内ページ（main / develop への導線）
├── README.md                  # このドキュメント
├── main/                      # main ブランチのビルド成果物
│   ├── index.html             # ダウンロード・インストール案内ページ
│   ├── updatePlugins.xml      # カスタムプラグインリポジトリ XML
│   └── downloads/
│       └── *.zip              # 配布プラグインアーカイブ
└── develop/                   # develop ブランチのビルド成果物
    ├── index.html
    ├── updatePlugins.xml
    └── downloads/
        └── *.zip

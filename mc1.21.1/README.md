# Extended Multi Page Chest (empc)

大容量のマルチページチェストを追加する Minecraft Mod です。
**NeoForge 1.21.1 版**（Forge 1.20.1 版 v1.0.4 からの移植）

Adds ultra-large capacity multi-page chests. *(English below)*

## 動作環境

| 項目 | バージョン |
|------|-----------|
| Minecraft | 1.21.1 |
| NeoForge | 21.1.252 以降 |
| Java | 21 |

任意連携: Jade / The One Probe（チェストコントローラーのリンク情報を表示）、
AE2 の ME ストレージバス / Refined Storage の外部ストレージ。

## 追加要素

### マルチページチェスト

1 ページ 117 スロット（13 × 9）。GUI 下部の `<` `>` ボタンでページを切り替えます。

| チェスト | ページ数 | 総スロット数 |
|----------|---------:|-------------:|
| マルチページ コア チェスト | 1 | 117 |
| 鉄 マルチページ チェスト | 2 | 234 |
| 金 マルチページ チェスト | 4 | 468 |
| ダイヤモンド マルチページ チェスト | 8 | 936 |
| エメラルド マルチページ チェスト | 16 | 1,872 |
| ネザライト マルチページ チェスト | 32 | 3,744 |

ホッパー・パイプ・AE2 / RS などからはチェスト全ページが 1 つのインベントリとして見えます。

### チェストコントローラー / チェストリンクカード

1. チェストリンクカードでチェストコントローラーを右クリックして登録します。
2. カードでチェスト（本 Mod のチェスト、バニラのチェスト・ラージチェスト等、アイテムを持てるブロック）を右クリックするとコントローラーにリンクされます。
3. カードを持って左クリックで「追加モード / 削除モード」を切り替えます。削除モードで右クリックするとリンクを解除します。

- リンク可能範囲: コントローラーから 10 ブロック以内
- 最大リンク数: 16
- カードを持っている間、範囲とリンク済みチェストが枠線で表示されます。

コントローラーはリンクされた全チェストを 1 つのインベントリとして外部へ公開します。

### AE2 / Refined Storage と使う場合

1 つのチェスト（またはコントローラー）に複数のストレージバスを付けた場合、
中身を公開するのは **最初に接続したバス 1 つだけ** です。他のバスには空のインベントリとして見えます。
担当のバスを外すと、残っているバスが自動的に引き継ぎます。

> チェストとそのチェストをリンクしたコントローラーの両方にストレージバスを付けると、
> 同じアイテムが 2 か所から見えるため二重に数えられます。どちらか一方に接続してください。

## 変更履歴

### 1.0.5（NeoForge 1.21.1）

- NeoForge 1.21.1 へ移植
  - リンクカードのデータを ItemStack の NBT からデータコンポーネント（`empc:linked_controller` / `empc:remove_mode`）へ移行
  - データパックのディレクトリ名・レシピ / 進捗の形式を 1.21.1 形式へ更新
- **修正**: チェスト / チェストコントローラーに AE2・RS のストレージバスを複数付けると、端末上のアイテム数がバスの数だけ倍になる
  - AE2・RS はバスごとに独立したストレージとして数え、同一インベントリの重複排除を行わないため。中身を公開するバスを 1 つに限定しました。
- **修正**: 高速な搬入・搬出でアイテムが消失・増殖する
  - 搬入時に呼び出し元の ItemStack をそのまま保持していた（後から呼び出し元が変更すると中身も変わる）
  - 外部へ内部の ItemStack 実体を返していたため、AE2 / RS などの差分監視が変化を検出できず、端末の数が実数とずれていた
  - 破壊済みチェストへの古い参照（コントローラー経由など）に搬入でき、そのアイテムが消失していた
  - コントローラーがアクセスの度にリンク先を走査し直しており、スロット番号の割り当てが処理の途中で変わりうる上に非常に重かった（1 tick 単位でキャッシュ）
  - ページ切り替え直後の操作が、サーバー側では別のページに適用されることがあった（ページ番号をサーバー主導で同期し、切り替え完了までスロット操作を止めるように変更）
- **修正**: 空ファイルだった `mineable/axe` タグを削除（読み込みエラーの原因）
- **修正**: The One Probe 連携で ID の型が不正だった
- 1.20.1 版で作成したワールドを移行した場合、チェストの中身・コントローラーのリンク・リンクカードの設定を自動的に変換します

### 1.0.4（Forge 1.20.1）

- 1.20.1 版の最終バージョン

## ビルド

```sh
./gradlew build
```

成果物は `build/libs/empc-<version>.jar` に出力されます。

## ライセンス

All Rights Reserved. 詳細は [LICENSE.txt](LICENSE.txt) を参照してください。
NeoForged MDK 由来のビルド用ファイルは [TEMPLATE_LICENSE.txt](TEMPLATE_LICENSE.txt)（MIT）に従います。

---

## English

**Extended Multi Page Chest** adds multi-page chests with up to 3,744 slots
(117 slots per page, 1–32 pages depending on the tier), plus a **Chest Controller**
that exposes up to 16 linked chests (within 10 blocks) as a single inventory.

- Register a controller by right-clicking it with a **Chest Link Card**, then right-click chests to link them.
  Left-click with the card to toggle add / remove mode.
- When several AE2 storage buses or Refined Storage external storages are attached to the same chest or controller,
  only the first one exposes the contents; the others see an empty inventory and take over automatically if it is removed.
  This prevents the item count from being multiplied by the number of buses.

Requirements: Minecraft 1.21.1, NeoForge 21.1.252+, Java 21.
Optional integrations: Jade, The One Probe, Applied Energistics 2, Refined Storage.

License: All Rights Reserved (see [LICENSE.txt](LICENSE.txt)).

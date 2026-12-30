# MemoDrop / メモポイ

手書き専用・1ページの使い捨てメモ(Android, Kotlin)。下から上へめくって破って消す。

## ビルド・実機確認
- USBデバッグ有効のスマホを接続して `./gradlew.bat installDebug`(Windows)
- 起動: `adb shell monkey -p com.memo.drop -c android.intent.category.LAUNCHER 1`
- adb: `C:/Users/ecino/AppData/Local/Android/Sdk/platform-tools/adb.exe`
- Wi-Fi経由のブラウザ確認(index.html)はスマホ側で接続できず断念。USB実機で確認する。
- 保存データ消去: `adb shell pm clear com.memo.drop`

## 構成
- `HandwritingCanvas.kt`: 描画・めくりアニメ・保存復元・表紙演出
- `MainActivity.kt`: 起動処理・効果音・広告表示・課金連携
- `BillingManager.kt`: 買い切り課金(商品ID `remove_ads`)
- 効果音: `res/raw/tear_sound.mp3`(破く瞬間に再生)
- 多言語: `values`(英語)/`values-ja`(日本語)。画面文言は必ずstringsに置く

## 仕様・決定事項
- 手書きは座標をJSONでSharedPreferencesに保存。起動時に復元
- 起動時、メモが空のときだけ表紙(鉛筆の絵)が約1.8秒後に自動でめくれる。メモがあれば演出なし
- 下部のめくり帯は「わずかに傾けた平らな帯+影」で確定(`drawCornerCurl`)。ロール表現・隅だけの表現は不採用
- 線の太さ `strokeWidth = 8f`
- ペンの色: 広告削除の購入者のみ。購入後は広告帯が消え、「広告を消す」帯の位置に色の丸6個(黒・赤・青・緑・黄・茶)と消しゴムが並ぶ。消しゴムは触れた線を1本ずつ消す方式(選択状態は保存せず、再起動でペンに戻る)。色は線ごとに保存(旧形式の保存データは黒として読む)。商品名・ストア説明は「広告を消す+ペンの色」に揃える
- 収益化: 無料+上部バナー広告(横長320x50)、100円の買い切りで広告削除(月額ではない)
- パッケージ名(applicationId): `com.memo.drop`(Play Consoleに登録済みの名前。コードのnamespaceは `com.memodrop` のまま)
- ビルド設定: Kotlin 2.2.21 / compileSdk 36 / targetSdk 36 / minSdk 24

## 公開前TODO
- R8(難読化・縮小)を有効化済み(`minifyEnabled true`)。proguard-rules.proの全体keepは削除。署名済みreleaseのAPKで起動・手書き・点・めくり・課金クライアント初期化・広告SDK起動までは実機確認済み(2026-10-24)。広告の表示と課金購入の流れは未確認(スマホのプライベートDNSがAdGuardだと広告が出ない)
- 【重要】`app/build.gradle` の `useTestAds = true` の間は、releaseビルドもテスト広告になる(クローズドテスト業者の依頼で、テスト期間中は本番広告を使わない)。**本番公開用のAABを作る前に必ず `useTestAds = false` にして、versionCodeを上げて作り直す**
- AdMob: 本番IDはreleaseビルド、テストIDはdebugビルドに `app/build.gradle` の resValue で設定済み(開発中に本番広告を自分でタップしない)
- Play Consoleで `remove_ads`(100円・管理対象アイテム)を作成
- 署名鍵作成、AABでリリースビルド
- アプリアイコン作成(現在は標準アイコン)
- プライバシーポリシー作成(日英)。内容: 広告(AdMob)・課金(Google Play)を利用、手書きメモは端末内のみ保存。公開URLと連絡先メールが必要
- EEA向けに配信する場合はUMP同意フォームが必要(未実装)
- ストア掲載情報は英語版も登録(タイトル MemoDrop / メモポイ)

## 状況
- 別アプリ(radar zone)のクローズドテスト(13日目、2026-10-23時点)が終わり公開できたら、MemoDropのクローズドテストを開始する(ユーザーから連絡が来る)
- 最新のAAB: versionCode 12(本番広告、useTestAds = false)(`app/build/outputs/bundle/release/app-release.aab`)。アップロード後は `remove_ads`(100円)を作成、名前・説明は「広告を消す+ペンの色と消しゴム」に揃える

## 注意(実装メモ)
- targetSdk 36 は edge-to-edge 強制。`MainActivity` でシステムバーのinsetsをルートのpaddingに反映している
- めくり帯の描画オブジェクトは `onSizeChanged` でキャッシュ(onDrawで生成しない)
- 手書きの点(濁点)は2点目を0.1pxずらして1本の線として扱う

## 署名・公開の進捗(引き継ぎ)
- 署名鍵: プロジェクト直下に `memodrop-upload.keystore` と `.signing.env`(パスワード入り)を作成済み。`.gitignore` で除外済み(`.gitignore` の変更は未コミット)。中身は会話・ログに出さない
- GitHub Pages のデプロイは修正済み
- 署名設定済み(`app/build.gradle`。`.signing.env` または同名の環境変数から読む。鍵が無い環境ではリリースは未署名になるだけでビルドは通る)
- リリースAAB: `./gradlew.bat bundleRelease` → `app/build/outputs/bundle/release/app-release.aab`(署名済みでビルド確認済み。versionCodeはアップロードごとに増やす)
- アイコン作成済み(青緑背景+黄色い鉛筆)。`python tools/make_icon.py`(プロジェクト直下で実行)でアダプティブアイコン・旧端末用PNG・Playストア用 `store/icon-512.png` を再生成できる
- プライバシーポリシー作成済み: `privacy.html`(日英、連絡先 ecinojo@gmail.com)。公開URL(Pages): https://radar-xz-one.github.io/MemoDrop/privacy.html (プッシュ後に表示を要確認)
- AdMob本番ID設定済み(versionCode 10)。残り: Play Consoleの申請作業

## 状況(2026-10-24以降)
- MemoDropのクローズドテスト開始済み(versionCode 7公開、8は最適化版で追加済み)。業者(ココナラ)に依頼予定。Googleグループの登録がうまくいかず、メーリングリスト(個別Gmail)で進める方針
- RADARZONEは本申請済みで審査待ち
- 本審査前にやること: 100円アイテム `remove_ads` の作成確認、`useTestAds = false` で本番広告AAB作成(versionCodeを上げる)、欧州(EEA/UK/CH)を外すかUMP実装かの決定、本申請の質問には事実のとおり短く回答(業者に依頼/フィードバックなし/機能面の修正なし)

## 今後のアップロード予定(2026-10-25時点)
- 現在クローズドテスト中。今後、2〜3回アップロード(アップデート)する予定
- 次のversionCodeは9以降。アップロードごとに必ず上げる(現在8)
- テスト期間中は `useTestAds = true` のまま(業者の依頼)。本番公開用AABを作るときだけ false にする
- 正しい作業フォルダは C:/Users/ecino/MemoDrop 。C:/Users/ecino/メモポイ は不要な旧ひな形(削除予定。使用中で未削除。消すときはごみ箱へ移す形で)

## 欧州の扱い(2026-11-02決定)
- 本番公開では EEA・イギリス・スイス を配信国から外す(UMP未実装のため)。まず公開を優先し、欧州対応は公開後に検討する(UMP実装+AdMobの同意メッセージ作成)

## 本番公開(2026-11-09)
- 本番申請は承認済み。本番用AAB: versionCode 12、`useTestAds = false`(本番広告ID入り、ビルド確認済み)
- 本番リリース作成時に、配信国から EEA・イギリス・スイス を外す
- 公開後: AdMobのアプリのリンク(ストアとのひも付け)と承認を行う

## 公開済み(2026-11-11時点)
- 製品版公開済み。最新: versionCode 13(本番広告、`useTestAds = false`)。起動時と画面復帰時(`onResume`)に購入状況を確認。`allowBackup=false`
- AdMob: アプリ確認済み・承認済み。ウェブサイト `https://radar-xz-one.github.io`(別リポジトリ `radar-xz-one/radar-xz-one.github.io`、`app-ads.txt` と確認用metaタグ入り)をPlayの掲載情報に登録済み
- 配信国は146か国(EEA・英国・スイスは除外)。欧州対応(UMP実装+AdMob同意メッセージ)は今後の課題
- 払い戻し: Play Consoleから手動で払い戻すと、端末のPlayが購入済みを返し続けることがある。テスト以外ではConsoleから払い戻さない。アプリ側の対応はしない方針
- 課金があるため、開発者の住所がストアに公開される(Google仕様で回避不可。様子見)
- 広告は自分でタップしない。確認は課金していない別アカウントで行う
- アップロードごとにversionCodeを上げる(次は14)

## GDPR/UMP対応(2026-12-02)
- versionCode 14: UMP(`user-messaging-platform:3.2.0`)で同意取得を実装。広告初期化前に同意確認、同意が必要な地域のみフォーム表示。`canRequestAds()` が true のときだけ広告を読み込む。拒否しても非パーソナライズ広告は出る(正常)
- 同意が必要な地域では「広告を消す」帯の左に「プライバシー設定」リンクを表示(`showPrivacyOptionsForm` で再表示)
- debugビルドのみ `ConsentDebugSettings` でEEA強制+テストデバイスID `BCB1D0C7B4DE8532FEE26216513D0A84`。実機でフォーム表示・同意後の広告・リンク再表示・拒否時の記録(IABTCF全0)を確認済み
- AdMob側のGDPRメッセージはユーザーが作成・公開済み(対象はEEA・英国・スイス、「同意しない」ボタンあり)
- 公開後にPlay Consoleで配信国にEEA・英国・スイスを足す(まだ足していない。v14公開前に足すと同意なしで広告が出てポリシー違反になる)

## 監査対応(2026-12-19、versionCode 15)
- `ACTION_CANCEL` ではめくりを確定しない(元に戻す)。アニメ中でも `UP/CANCEL` を処理してフラグ残りを防止
- 画面復帰時の購入再確認で消しゴム選択が解除されないよう、購入状態が変わったときだけUIを更新
- 課金: 接続切れなら `refreshOwned()` / `purchase()` で再接続
- 同意: 前回同意済みなら先に広告初期化、失敗時も「プライバシー設定」判定、破棄済みActivityは無視。`onPause/onResume` で広告を pause/resume
- `.gitignore` の `gradle` 除外を削除(ラッパーを追跡)。リモートURLから認証情報を除去(トークンはGitHub側で失効させること)
- 未対応(必要になったら): 確定済みの線のBitmapキャッシュ、座標のdp化、`onDraw` 内のオブジェクト生成削減

## versionCode 16(2026-12-30)
- 消しゴムを部分消去式に変更: 触れた部分の点だけを除去し、線は残り部分に分割される(保存形式は同じ)。`eraseAt`/`insertStrokePiece` 参照
- Edge-to-edge対応: `androidx.activity:activity:1.10.1` を明示追加し `enableEdgeToEdge()` をonCreateで呼ぶ(Play Consoleのエッジツーエッジ警告対策)。AppCompat 1.7.1に更新
- 実機確認済み: 線の途中消去で2本に分割・全消去・再起動後の復元

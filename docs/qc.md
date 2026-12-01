# QC 証拠ログ

固定ケース集に対して実施記録を追記していく。判定は deterministic な確認（ビルド、コード照合、ピクセル実測）を先に、AI の印象判定は補助、人（ユーザー）の判定は別欄に残す。

## 固定ケース
- QC-01 月表示： 2026年12月（37件）が欠けなく描画される
- QC-02 複数日帯： 「帰省」が 12/30→1/2 に連続した帯で表示される
- QC-03 終日と時間指定の区別： 終日は帯。時間指定は単日なら時刻つきテキスト、複数日にまたがる場合は帯で表示される
- QC-04 日ポップアップ： 日付タップでその日の予定一覧と見出しアイコン3つが出る
- QC-05 下部タブ： カレンダー切替ができ、選択中タブにカレンダー色の線が出る。非表示にしたカレンダーは灰色になる
- QC-06 スクロール： 月表示の縦スクロールが引っかからず滑らか（人判定）
- QC-07 文字の収まり： 予定名が文字の途中で切れない（人判定＋スクショ）
- QC-08 色の質感： 帯と文字の見た目が BC と同等に感じる（人判定。色値の根拠は REQUIREMENTS.md §7 の実測）

- QC-09 「今日」の更新： 日付をまたいで画面に戻ったとき、今日の強調と今日ボタンの移動先が当日になる（T-102 の回帰確認）
- QC-10 フォント倍率： 端末の文字サイズを最大にしても、予定テキストが重ならずセル内に収まる（T-103 の回帰確認）

- QC-11 データ連携： 実データの変更反映、同期ラグ、オフラインのキャッシュ・鮮度表示、取得失敗時のエラー帯と再試行を照合する（仕様は REQUIREMENTS.md §8）。

- QC-12 v2 書き込み対応： 再同意後の読み取り、作成・編集・削除と Web の一致、表示タブ選択の再起動後の保持を確認する（REQUIREMENTS.md §8）。

- QC-13 シリーズ編集： 適用範囲、マスターへの更新・移動、例外の保持と Google カレンダー Web の一致を確認する（REQUIREMENTS.md §8.1）。

- QC-14 デザイン刷新と起動性能： ライト／ダークの見た目、モーションの心地よさ、起動から予定入りの月表示までの秒数、グリッドの予定文字の読みやすさを確認する（REQUIREMENTS.md §9）。デザイン刷新後の単日予定は月グリッドでタイトル、日ポップアップで時刻を表示する。日ポップアップの操作と色の見た目は §9 に従う（変更前の基準は QC-03／QC-04／QC-08）。

## 実施記録の様式

新しい記録はこの型で書く：
- 日付 / 対象（commit・CI run への参照）
- 入力・経路（どの操作・どの画面か）
- 状態（データ・端末・文字倍率など前提）
- 結果（実測値や出力。証拠ファイルのパス）
- AI判定 / 人判定（別々に） / 理想 / 対策

## スクショテスト（EM-1）の運用手順

JVM スクショテスト（Roborazzi + Robolectric、エミュレータなし）で主要画面の描画を固定する。Phase 1（案D）の仕組みであり、操作のテストではない（操作は Phase 2 の EM-2）。

- 実装: `app/src/test/java/jp/hayashida/musecal/ScreenshotTest.kt`
  - `month_view.png`: 月表示（サンプルデータ、2026年12月、「今日」は 2026-12-16 に固定。V1-1 統合後はアカウント帯つき。テスト用メールアドレスは固定ダミー）
  - `day_popup_dec16.png`: 12月16日のセルを実際にタップして開いた日ポップアップ
  - `sign_in_guide.png`: 未ログイン案内画面（V1-1 の SignInScreen を未サインイン状態で描画）
  - 前提は固定する： 画面 w360dp-h800dp-xxhdpi（1080x2400px）、タイムゾーン Asia/Tokyo、SDK 35
- ベースラインの置き場: `app/src/test/screenshots/`（git 管理する。ここが正本）
- 検証（通常運用）: `scripts/check.sh` と CI の `testDebugUnitTest` が verify モードで比較し、差分があればテスト失敗になる。失敗時は `app/build/outputs/roborazzi/` に `<名前>_actual.png`（今回の描画）と `<名前>_compare.png`（Reference/Diff/New の比較画像）が出るので、まずそれを見て「意図した変更か、崩れか」を判定する。CI では同ディレクトリが成果物 `roborazzi-outputs-<sha>` として常時（失敗時も）アップロードされる
- ベースラインの更新（意図した見た目の変更のときだけ）:
  1. `./gradlew recordRoborazziDebug` を実行する
  2. `app/src/test/screenshots/` の差分を目視確認してから、コード変更と一緒に commit する
  3. 意図しない差分でベースラインを更新して誤魔化さない。崩れは実装側を直す
- 注意: Roborazzi はプロパティ未指定だとキャプチャ自体が無効になるため、`app/build.gradle.kts` で通常実行時は `roborazzi.test.verify=true` を既定にしている。この設定を消すと検証が静かに無効化されるので消さないこと。対象は Roborazzi が実行される単体テストタスク（test&lt;Variant&gt;UnitTest）だけに限定し、verify 強制を外すのは「そのタスクと同じ variant の record / compare Roborazzi タスク（または variant なしの集約タスク）が要求されたとき」だけ（Codex レビューの低指摘への対応。以前は要求タスク名に record/compare を含むと全 Test タスクの verify が外れていた）

## 視覚系ケースの一次判定と最終判定（EM-3）

QC-03（終日・時間指定のレイアウト）、QC-04/05/07/08、および QC-06 に関連する表示・操作結果は「エージェント一次判定 → ユーザーは最終判定のみ」で確認する。固定ケースの判定条件と過去の人判定は変更しない。

1. エージェントが対象コミットの Roborazzi 基準画像を目視し、verify の結果も確認する。差分が出た場合は基準・actual・compare を照合し、どの位置の何（帯・文字・色・配置等）がどう変わったかを言語化して仕様と照合する。比較成功だけで見た目を受理しない。基準画像の更新は EM-1 の運用手順に従う。
2. 続いて CI エミュレータ（EM-2）の該当ステップの証拠画像を確認し、必要な XML・semantics・notes.txt と操作前後の表示を照合する。run・対象 SHA・成果物名・画像名を残す。サンプル月表示と実アプリの未ログイン画面という試験範囲を明示する。対象変更の証拠が無ければ未実施・判定不能とし、過去 run を変更後の証拠にしない。
3. 実データの表示内容を確認する必要がある場合は、コネクタで取得した ground truth と突き合わせる。対象期間・タイムゾーン・取得時点・カレンダーの対応を揃え、件数・タイトル・色・終日/時間の別など該当項目を照合する。未取得なら未確認とする。実アカウントの認証・保持・切替状態はこの照合だけでは確認済みにしない。公開ログには新たな個人情報・秘密値を転記しない。
4. 一次判定の所見・証拠・残件をユーザーに渡し、見た目の最終判定を受ける。受領までは受理待ちとし、エージェントのレビュー受理とユーザーの UI 受理を区別する。

実機でしか判断できない QC-06 の滑らかさの体感、実アカウントの状態、タッチ操作感、機内モード切替などの端末操作は、最初からユーザーの実機確認に割り当てる。エミュレータのスクロール前後画像や画素差は移動結果の証拠に限る。静止画で判定できない滑らかさ・応答・遷移等を「一次判定で適合」と記載せず、実機判定待ちとする。

一次判定は下の実施記録の様式で追記し、次を明記する。

- QC 番号と確認範囲（例: QC-03 の帯と時刻表示、QC-06 の移動後表示のみ）、判定者、対象 commit、前提条件。
- 使用した証拠のパスまたは CI run・成果物・ファイル名と観察内容。差分の説明と仕様の根拠。未使用の手段は未実施または対象外の理由。
- 範囲ごとの AI 一次判定「適合 / 不適合 / 判定不能」。証拠不足や静止画では測れない項目は判定不能とし、ケース全体の適合に拡張しない。
- 別欄の人判定（未受領なら「未確認・受理待ち」）。ユーザーに残す具体的な実機操作と最終判定、修正箇所、仕様判断が必要なら「要判断」。

## 実施記録

### 2026-11-21 v0（commit 0cd52b5 以前〜v0 配布時点）
- 経路: Codex レビュー（work/review_v0.md）＋ユーザーの実機確認
- QC-01〜03: AI判定=概ね適合（構造は仕様どおり）。人判定=未実施（個別には未確認）
- QC-04: AI判定=不適合（見出しアイコン3つが未実装）→ T-101 で対応
- QC-06: 人判定=不適合（「少しだけカクカク」）→ T-105 で対応
- QC-07: 人判定=不適合（文字が途中で切れる）→ T-106 で対応
- QC-08: 人判定=不適合（「色の質感がチープ」）→ T-107 で対応

### 2026-11-21 v0.1（commit 3834e8e）
- 経路: Claude Code 実装、Muse がコードと CI ビルドで検品。実機判定はユーザー待ち
- QC-04: AI判定=適合（コードにアイコン実装を確認）
- QC-05: AI判定=適合見込み（タブ等幅化と色線の修正をコードで確認）
- QC-06/07/08: 人判定待ち

### 2026-11-21 v0.2 / T-107（commit e76e9be）
- 経路: Claude Code が BC と MuseCal のスクショをピクセル実測して実装。色値（Events.kt）は無変更
- 実測で判明: BC の帯は角丸なし、帯文字は標準の太さ。帯の高さ約34px に合わせ帯文字を 11sp に変更（副作用: 1セルに入る行数が増える）
- QC-08: 人判定=要改善（2026-11-21 ユーザー実機判定「色もうちょい鮮やかというか、濃ゆくて、しっかりしててもいいかも」）→ T-108 で色を鮮やか・濃くする方向へ仕様 §6 を更新して対応
- QC-05: 実機スクショでタブの色線が表示されていることを Muse が目視確認（2026-11-21）
- QC-06/07: 人判定は未受領（継続）

### 2026-11-21 v0.3 / T-108（ブランチ claude/t108-vivid-color）
- 経路: Claude Code 実装。仕様 §6 にユーザーの方向（BC 実測一致より鮮やかさ・濃さ優先）を追記してから着手
- 入力・経路: 月表示の単日・時間指定予定の文字色（Events.kt の色ユーティリティ → MainActivity の drawWeek）
- 状態: 帯はパレット原色のまま無変更。文字色の経路のみ変更
- 結果: 旧 readableOn（コントラスト比 3.2 に届くまで黒/白へ lerp し、色相が動き淡くなりがち）を廃し、textShade に置換。定義は HSL で色相・彩度を保持し、明るい背景では L' = L × 0.72、暗い背景（選択セルの黒）では対称に L' = 1 − (1 − L) × 0.72。代表色の変換は単体テスト TextShadeTest（6件）で固定し全通過： #DC2127→#9E181C、#FBD75B→#F0BC06、#FFB878→#FF810F、#5484ED→#1651D1（いずれも白背景）、#FBD75B→#FCE289（黒背景）。`assembleDebug testDebugUnitTest` 成功（lintDebug は VM の中継 TLS 問題のためローカル未実施、CI が gate）
- AI判定 / 人判定: AI判定=実装済み（証拠つき） / 人判定=適合（2026-11-21 ユーザー実機判定「いいねみやすい」。月表示と日ポップアップの実機スクショが証拠。係数 0.72 のままで確定）
- 理想 / 対策: 実機で「鮮やか・濃い」と感じられること。人判定で不足なら係数 0.72 を調整する → 適合のため調整なし

### 2026-11-21 EM-1 スクショテスト基盤（ブランチ claude/em1-screenshot-tests）
- 経路: Claude Code 実装（changes/2026-11-21-emulator-verification の EM-1）。Roborazzi 1.30.1 + Robolectric 4.14.1 を選定（理由: tasks.md の指定が Roborazzi であり、Robolectric のネイティブ描画なら Canvas/drawBehind の実描画がそのまま PNG になり、日セルへの実タップでポップアップも開けるため）
- 入力・経路: 月表示（2026年12月・サンプル37件・「今日」= 2026-12-16 固定）と、12月16日セルをタップして開く日ポップアップを JVM 上で描画
- 状態: w360dp-h800dp-xxhdpi（1080x2400px）、Asia/Tokyo、SDK 35、フォント倍率 1.0
- 結果: ベースライン2枚を `app/src/test/screenshots/` に生成し目視確認した（月表示は QC-01/02/03 の構造どおり、日ポップアップは「3 予定」＋見出しアイコン3つ＋予定3件）。record を2回実行しても同一ハッシュで決定的。`assembleDebug testDebugUnitTest lintDebug` 全通過（ScreenshotTest 2件＋TextShadeTest 6件）
- 差分検出の実証: 試験変更として MainActivity の TodayBg を #FFF4C2 → #00FF00 に変えて通常の `testDebugUnitTest` を実行 → monthView_dec2026 のみ FAILED（AssertionError: Roborazzi … is changed、差分率 1.61%、比較画像 `month_view_compare.png` で 16 日セルだけが差分として示された）。試験変更は戻し済みで、戻した後は全通過
- AI判定 / 人判定: AI判定=適合（描画の固定と差分検出を証拠つきで確認） / 人判定=未実施（ベースラインの見た目自体は v0.3 で人判定済みの画面の固定であり、新規の見た目判定は不要と Muse が判断したらその旨を残す）
- 理想 / 対策: 変更のたびに after スクショが自動で残り、崩れが gate で止まること。未ログイン案内画面は V1-1 統合後に追加する（EM-1 の残件）
### 2026-11-21 v1 V1-1 ログイン基盤（ブランチ claude/v11-signin）
- 経路: Claude Code 実装（worktree .worktrees/claude-v11）。レビューは別エージェント（Codex）待ち
- 内容: Credential Manager（GetGoogleIdOption）でサインイン状態を確立し、Calendar 認可は AuthorizationClient（scope は calendar.readonly のみ要求）に分離（CalendarAuth.kt が認証の窓口）。未サインイン時はサンプル予定を出さず案内画面のみ（V1-5 の未ログイン画面を兼ねる）。サインイン済みはヘッダー下の細い帯にメールアドレスとサインアウトを表示。月表示のデータはまだサンプル（実データ接続は V1-3）
- 証拠: `scripts/check.sh` 成功（assembleDebug / testDebugUnitTest / lintDebug すべて OK）。単体テスト 7 件全通過（TextShadeTest 6 件＋CalendarAuthTest 1 件: scope 定数の文字列が読み取り専用であることを検証 ※実際の要求一覧そのものの検証は下記のレビュー条件対応で強化）
- 環境メモ: ローカル lint が落ちていた既知問題は、toolchain/truststore.jks に中継プロキシの CA（Hatch Sandbox Egress CA）が含まれていなかったことが原因と判明し、CA を追加して解消した（リポジトリ外の環境修正）。あわせて応答しなくなっていた auth_relay_proxy を再起動した
- AI判定 / 人判定: AI判定=実装済み（ビルド証拠つき） / 実機検証=**未実施**。Google Cloud 側の OAuth クライアント作成が未完了で、Credential Manager 用の Web クライアント ID（R.string.google_web_client_id）もプレースホルダのため、実機サインインはまだ成功しない。クライアント ID 設定後に「実機でログインできる・再起動後も保持される・サインアウトで案内画面に戻る」を確認する。固定ケース化は V1-6 で行う

### 2026-11-21 v1 V1-1 レビュー条件対応（ブランチ claude/v11-signin）
- 経路: Codex レビュー（条件付き受理可）の指摘1（中）への対応を Claude Code が実施
- 内容: (1) CalendarAuthTest を強化。従来は scope 定数（CALENDAR_READONLY_SCOPE）の文字列しか検証しておらず、認可要求のリストに別 scope が混入しても通過する状態だった。要求 scope の集合を `CalendarAuth.REQUESTED_SCOPE_URIS` に集約し（認可要求は必ずこの一覧から組み立てる）、テストがその一覧そのものについて「calendar.readonly 1 件のみ」であることを検証するようにした。なお Scope オブジェクトの生成は GMS の Preconditions 経由で android.text.TextUtils を呼ぶため JVM 単体テストでは実行できず、一覧から Scope への変換（1 対 1 のラップ）はテスト対象外。(2) Google Cloud プロジェクト「musecal」の Web クライアント ID を `R.string.google_web_client_id` に実値差し替え（クライアント ID は公開情報。シークレットは不使用・未記録）
- 証拠: `scripts/check.sh` 成功（assembleDebug / testDebugUnitTest / lintDebug すべて OK）。単体テスト 8 件全通過（TextShadeTest 6 件＋CalendarAuthTest 2 件）
- AI判定 / 人判定: AI判定=レビュー条件対応済み / 実機検証=**未実施**（ユーザーの実機でログイン試行待ち）。V1-1 の完了条件（実機でログインできる・再起動後も保持される）は未確認のため、V1-1 は未完了のまま

### 2026-11-21 EM-1 条件対応・3画面目追加（ブランチ claude/em1-screenshot-tests）
- 経路: Codex レビュー（条件付き受理可）への対応を Claude Code が実施。現行 main（1614531、V1-1 統合済み）を本ブランチへマージ（マージコミット 72e5ec1）。競合は本ファイルの実施記録セクションのみで、両側の記録（EM-1 基盤と V1-1 の2件）を意味を保って併記して解消。changes/2026-11-21-emulator-verification/ はブランチ側の追跡版を正本とした
- 3画面目（未ログイン案内画面）: ScreenshotTest に `signInGuide_signedOut` を追加し、V1-1 の SignInScreen を未サインイン状態で描画。ベースライン `sign_in_guide.png` を新規固定し目視確認した（黒ヘッダー＋アプリ名＋説明3行＋「Google でログイン」ボタン。サンプル予定は出ていない）。あわせて月表示は V1-1 のアカウント帯（テスト用固定ダミーのメールアドレス＋サインアウト）を反映して `month_view.png` を再記録し目視確認。日ポップアップのベースラインは不変。SignInScreen は本テストから参照するため private → internal に変更（MainActivity.kt）
- CI 成果物: `.github/workflows/build.yml` に `app/build/outputs/roborazzi/` を `if: always()` でアップロードする step を追加（成果物名 `roborazzi-outputs-<sha>`、permissions の変更なし。EM-2 に先立つ小追加として Muse の指示・承認済み Phase 2 の範囲内）
- verify 絞り込み（Codex 低指摘）: `app/build.gradle.kts` の verify 強制を、Roborazzi が実行される単体テストタスク（test&lt;Variant&gt;UnitTest）に限定し、強制を外す条件を「同じ variant の record / compare Roborazzi タスク（または集約タスク）が要求されたとき」だけに変更。実証: 絞り込み後も通常の `testDebugUnitTest` で試験変更（TodayBg #FFF4C2 → #00FF00）を与えると monthView_dec2026 が FAILED になり、`month_view_actual.png` / `month_view_compare.png` が出力されることを確認（試験変更は戻し済み）。recordRoborazziDebug も正常に記録できることを確認済み
- 証拠: `recordRoborazziDebug` 成功（ベースライン3枚が決定）。`scripts/check.sh` とブランチ CI の結果は本記録の追記後に確定し、コミットメッセージと Muse への報告で参照する
- AI判定 / 人判定: AI判定=EM-1 完了条件（3画面）を満たす / 人判定=対象外（新規の見た目変更ではなく、既存画面の固定追加のため）

### 2026-11-21 v1 V1-1 実機検証（ユーザーの実機）
- 経路: ユーザーが v0.4（main 1614531 のビルド）を実機にインストールし、スクショ5枚で報告
- 結果: アカウント選択画面に本人のアカウントが表示され、kou1995yurin530@gmail.com を選択 → 「Google で確認されていません」警告（同意画面が Testing 状態のため想定どおり）を続行 → サインイン済みの月表示（メール帯＋サインアウトボタン）を確認。完了条件「実機で本人のアカウントでログインできる」を満たす
- 未確認: 再起動後のログイン保持、サインアウトで案内画面に戻ること（明示確認なし。次回起動時に自然に確認される見込み）
- AI判定 / 人判定: 人判定=ログイン成功（ユーザーの実機スクショが証拠）

### 2026-11-21 v1 V1-2 カレンダー一覧とタブ対応（ブランチ claude/v12-calendar-list）
- 対象: ブランチ `claude/v12-calendar-list`（main d0c81b7 から分岐）。CI run はコミットメッセージと Muse への報告で参照
- 入力・経路: 単体テスト（CalendarsTest）で calendarList → タブの対応づけを検証。スクショテスト（ScreenshotTest）は月表示のタブを calendarList 実物（2026-11-21 取得の3件）のフィクスチャから `mapCalendarTabs` で作って描画
- 状態: JVM（Robolectric）、w360dp-h800dp-xxhdpi、Asia/Tokyo。予定はサンプルのまま（V1-3 で差し替え）
- 結果: `scripts/check.sh` 成功（単体テスト 21件全通過、うち CalendarsTest 10件）。Roborazzi 3画面は verify で一致し、`recordRoborazziDebug` で再記録しても PNG の差分なし（month_view.png sha1 a85504c…）。月表示のタブ帯を切り出して目視し、メイン=#9fe1e7・AI木曜会=#fad165・日本の祝日=#9a9cff の色線を確認
- QC-05: AI判定=適合見込み（タブの ON/OFF を calendarId で判定、色線は calendarList の色） / 人判定=未確認（実機確認は V1-3 後に実データ版でまとめて行う）
- 未確認: 実機での calendarList 取得（実 API 呼び出し）と、各タブにそのカレンダーの予定だけが出ること（V1-2 完了条件。V1-3 後）
- レビュー条件対応（2026-11-21、Codex 条件1）: 取得要求をアカウントに紐づけ、今のアカウントと一致しない結果を捨てる `AccountRequestGate` を追加。固定ケース「取得中にサインアウト→別アカウントへサインイン」を `AccountRequestGateTest` で再現（遅れて返った前アカウントの結果は、新アカウントの結果の前後どちらで返っても反映されない）。結果: `scripts/check.sh` 成功（単体テスト 27件全通過、うち AccountRequestGateTest 6件）、`verifyRoborazziDebug` 一致（ベースライン変更なし）。UI 結合（実機でのサインアウト→別アカウント）は未確認
- 条件2（実機証拠とユーザー判定）: 未確認のまま据え置き（V1-3 後の実データ版でまとめて行う）

### 2026-11-21 BO ブランチ運用の仕組み化（ブランチ claude/branch-ops）
- 対象: ブランチ `claude/branch-ops`（main ed88928 から分岐）。`scripts/branch_ops.sh`・`.githooks/pre-push`・AGENTS.md「ブランチ運用」節。CI run はコミットメッセージと Muse への報告で参照
- 入力・経路: Claude Code が実行。(a) 本リポジトリで `scripts/branch_ops.sh audit`。(b) 検証用クローン（`work/branch-ops-demo/`。リモート役はローカルの bare リポジトリで、GitHub には触れない）を `work/branch_ops_demo.sh` で作り、audit → prune --dry-run → prune → audit
- 状態: (b) のクローンに用意したブランチ — A 統合済み＋worktree＋リモート（claude/demo-merged）、B 未統合＋worktree＋リモート（claude/demo-unmerged）、C 統合済みだが worktree に未コミット変更（codex/demo-dirty）、D 作りたて（コミット無し）をリモートにも push（claude/demo-fresh）、E 統合済みでリモートだけ（codex/demo-remote-only）
- 結果:
  - (a) 基準 origin/main (ed88928)。local main / remote origin/main が「main」、作業中の claude/branch-ops は「未着手」（コミット前に実行）。「結果: クリーン（統合済みなのに残っているブランチは 0 件）」、終了コード 0
  - (b) 掃除前の audit: 「要掃除 5 件（prune で消せる: 3 件 / 保留: 2 件）」、終了コード 2。dry-run は削除予定に A（local＋worktree＋remote）と E だけを挙げ、実行後もブランチ一覧は不変。prune で worktree .worktrees/claude-demo-merged、local claude/demo-merged、remote claude/demo-merged、remote codex/demo-remote-only を削除。bare 側に残ったのは main・claude/demo-unmerged・claude/demo-fresh。C の未コミットファイル wip.txt は残存。掃除後の audit は「消せる 0 件 / 保留 2 件」（C と、D のリモート）
  - 追加確認: main 以外の worktree から prune すると、git branch -d が拒否する状態のブランチは worktree も外さずに対象外として報告し、主作業ツリーから実行すると消えた
  - pre-push: 削除のみの入力 → 「ブランチ削除のみのためチェックを省略」exit 0。コードを送る入力（check.sh の無い場所）→ 従来どおり停止 exit 1
  - check.sh 成功（ローカル）、ブランチ CI Build APK run 44918250869 = success（a7cb8a0）。push 後の audit では origin/claude/branch-ops が「作業中 — 未統合」、結果はクリーン
  - 証拠ファイル: `work/branch_ops_demo.log`・`work/branch_ops_audit_real.log`（Git 管理外。再現は `bash work/branch_ops_demo.sh <scripts/branch_ops.sh の絶対パス>`）
- AI判定: 適合（完了条件 BO-2〜BO-4 を満たす）。実演の途中で「作りたてのローカルブランチと同名のリモートブランチが消える対象になる」欠陥を見つけて修正済み（同名ローカルが守られていればリモートも守る）
- 人判定: 未実施
- 理想 / 対策: 実際の統合で Muse が「統合 → prune → audit クリーン」を通して初めて運用として成立する（BO-6）

### 2026-11-21 BO Codex レビュー（不可）指摘3件の修正後の再実演（ブランチ claude/branch-ops）
- 対象: レビュー記録 `work/branch_ops_review_codex.md`（a7cb8a0 に対し判定「不可」）の指摘1〜3を修正したコミット（BO-7）。CI run はコミットメッセージと Muse への報告で参照
- 入力・経路: Claude Code が実行。`work/branch_ops_demo_v2.sh <branch_ops.sh>` で毎回 `mktemp -d`（/tmp/bo-demo-v2-*）に検証用クローンを作る（リモート役はローカル bare。GitHub には触れない。固定パスの rm -rf はしない）。同じ手順を修正前（a7cb8a0 の版）と修正後の両方で実行
- 状態: 従来の A〜E に加えて — F 統合済み・リモートも最新・worktree に未コミット変更（claude/demo-dirty-remote）[追加 a]、G 古い main から作り main へ fast-forward しただけ（reflog「Created from」「merge main: Fast-forward」の2件、独自コミット無し、リモートにも push）（claude/demo-ff-only）[追加 b]、H 統合済みだが upstream が古い（指摘1の再現条件）（claude/demo-stale-up）、I 統合済み・clean な worktree＋リモートで、prune 時に `git worktree remove` だけ失敗させる故障注入（PATH 先頭の git ラッパー）（claude/demo-wt-fail）
- 結果（修正前 a7cb8a0 の版）: 指摘を再現。audit で G と H のローカル・リモート、I が「要掃除」。dry-run の削除予定に local G・remote G・remote H・remote I。prune で local G（＋worktree）と remote G・H・I を削除（I は worktree 失敗でローカルが残ったのにリモートが消えた）。audit の「消せる」と dry-run の削除予定が不一致（local H が audit だけにある）
- 結果（修正後）:
  - (a) F: ローカル「要掃除(保留) — worktree に未コミットの変更あり」、リモート「要掃除(保留) — 同名のローカルブランチが 要掃除(保留) のため」。prune 後もローカル・リモート・wip.txt とも残存
  - (b) G: ローカル「未着手 — 自分のコミットが無い（作成・fast-forward のみ）」、リモートも保留。prune 後も両方残存
  - 指摘1: H はローカル「要掃除(保留) — git branch -d が拒否する状態（upstream … に未反映のコミットあり）」、リモートも保留で残存。I は「失敗: worktree … を外せませんでした」に続き「失敗: remote origin/claude/demo-wt-fail は同名のローカルブランチが削除できず残っているため残します」、prune の終了コード 1、ローカル・リモートとも残存
  - (c) audit で「要掃除」の5件（local A・I、remote A・I・E）と dry-run の削除予定5件が完全一致（diff 差分なし）。実際の削除は local A・remote A・remote E の3件で、残った2件（local I・remote I）は失敗として報告済み。「audit で要掃除でないのに消えたもの」は 0 件。掃除後の audit は「消せる 2 件（I）/ 保留 7 件」
  - 本リポジトリ: `scripts/branch_ops.sh audit --no-fetch` は claude/branch-ops（local・remote）が「作業中 — 未統合」、結果クリーン、終了コード 0。`bash -n` 成功
  - check.sh 成功（ローカル、assembleDebug / testDebugUnitTest / lintDebug OK。pre-push でも再実行され通過）、ブランチ CI Build APK run 44919196388 = success（5f3da7d）
  - 証拠ファイル: `work/branch_ops_demo_v2.log`（修正後）・`work/branch_ops_demo_v2_before.log`（修正前）（Git 管理外）
- AI判定: 適合（指摘1〜3の対応と追加ケース a〜c を満たす）。再レビューは未実施
- 人判定: 未実施

### 2026-11-21 BO 再レビュー P2（長い reflog）の修正後の再実演（ブランチ claude/branch-ops）
- 対象: 再レビュー記録 `work/branch_ops_rereview_codex.md`（5f3da7d に対し判定「不可」。指摘1・3は解消、指摘2の修正に P2 が残存）の P2 を修正したコミット（BO-8）。CI run はコミットメッセージと Muse への報告で参照
- 入力・経路: Claude Code が実行。`work/branch_ops_demo_v3.sh <branch_ops.sh>`（v2 の手順にケース J を追加。毎回 `mktemp -d` の /tmp/bo-demo-v3-* に検証用クローン、リモート役はローカル bare、GitHub には触れない）を修正前（5f3da7d の版）と修正後で実行
- 状態: 従来の A〜I に加えて — J 自分のコミット（空コミット）400 件を持ち main へ fast-forward 統合済み・clean な worktree・リモートあり（claude/demo-long）。reflog は 401 件。旧方式のパイプ（reflog | grep -Eq）を同じ reflog に対して実行すると PIPESTATUS=141 0（git reflog が SIGPIPE）を確認
- 結果（修正前 5f3da7d の版）: P2 を再現。local J が「未着手 — 自分のコミットが無い」、remote J も「要掃除(保留) — 同名のローカルブランチが 未着手 のため」。prune 後もローカル・リモート・worktree とも残存
- 結果（修正後）:
  - J: audit でローカル・リモートとも「要掃除」。dry-run の削除予定に local J（＋worktree）と remote J。prune で worktree .worktrees/claude-demo-long・local claude/demo-long・remote origin/claude/demo-long を削除
  - audit の「要掃除」7件（local A・I・J、remote A・I・J・E）と dry-run の削除予定7件が完全一致。実際の削除は local A・J、remote A・J・E の5件、残った I（local・remote）は故障注入による失敗として報告。「audit で要掃除でないのに消えたもの」0 件
  - 既存ケース A〜I: v2 の修正後ログと比べ、J の行・件数・コミット ID 以外の差分なし（F・G・H・I・D の保護と I の失敗時 exit=1 は不変）
  - 本リポジトリ: `scripts/branch_ops.sh audit --no-fetch` は claude/branch-ops（local・remote）が「作業中 — 未統合」、結果クリーン、終了コード 0。`bash -n` 成功
  - 証拠ファイル: `work/branch_ops_demo_v3.log`（修正後）・`work/branch_ops_demo_v3_before.log`（修正前）（Git 管理外）
- AI判定: 適合（BO-8 の完了条件を満たす）。再レビューは未実施
- 人判定: 未実施

### V1-4 キャッシュ・鮮度表示（2026-11-22、Codex）
- 固定ケース: 同一アカウントで再起動→キャッシュを表示→表示窓を裏で更新。機内モードでは前回分と最終取得日時を保持。別アカウント・サインアウトでは前アカウントを表示しない。重なり応答破棄後、表示週の欠落をスクロールなしで再取得する。
- JVM: EventCacheTest 5件を追加。実施結果・保存仕様は changes/2026-11-21-v1-google-sync/tasks.md の V1-4 を参照。
- 画像: month_view.png は「最終取得 M/d HH:mm」とメール省略部分のみを更新。比較差分は (145,207)–(420,239)。他2画面は不変。画像比較後の単体69件は失敗0、省略1。
- 実機ケースと見た目のユーザー判定は未実施・受理待ち（ユーザー側で確認）。独立レビューは Claude Code 待ち。

### 2026-11-22 V1-5 未ログイン・取得エラー（著者 Codex）
- 固定回帰: ScreenshotTest の signedOutRoot_hasOnlyGuide / failureWithoutCache_replacesMonth_andRetries / failureWithCache_keepsMonth_andWarnsOfAge / retryInProgress_disablesRetry。
- 画像: app/src/test/screenshots/fetch_error_empty.png（月グリッドなし）と fetch_error_cached.png（予定＋最終取得日時と警告）。追加2枚を目視確認。従来3枚は変更しない。
- 実機ではログアウト後の予定不存在、機内モードでキャッシュ有無の表示、通信復帰後の再試行、今すぐ同期との連打を確認する。実機スクショとユーザーによる UI 判定は未確認・受理待ち。

### QC-11 実機照合（2026-11-22）
- 対象・経路: ユーザーの実機 v0.5 / v0.7 / v0.8 の報告を既存記録から転記。本タスクで新たな実機試験やコネクタ計測は行っていない。根拠は [STATUS.md](../STATUS.md)「現在地」と [v1 tasks.md](../changes/2026-11-21-v1-google-sync/tasks.md) の V1-3・V1-5c。端末機種・文字倍率は記録にない。
- v0.5（V1-3、ユーザー報告）: Web 版で変更した予定が実機のアプリへ反映されることを確認。ただしラグあり。件数・全タイトル・色・終日/時間の別の網羅的一致を実機で確認した記録ではない。
- 同期ラグ（STATUS、2026-11-22 のコネクタ実測）: 約2分の遅れはスマホアプリ→Google サーバーの送信側。サーバー→アプリは取得すれば即。V1-3 当時の「同じ週に留まると再取得が走らないため」という説明から、後の切り分け結果を区別する。MuseCal 側の修正対象ではないとの記録。
- v0.7（STATUS、ユーザーのスクショ 2026-11-22 17:51）: 機内モード ON で予定と「最終取得 17:40」を表示。オフラインでのキャッシュ表示と鮮度表示は確認済み。
- v0.8（V1-5c、ユーザーのスクショ・報告 2026-11-22 18:28）: 予定は最新（最終取得 18:27）でも通信エラー帯が残り、再試行しても消えない症状を確認。エラー帯の表示は確認済みだが、再試行の成功を示す証拠ではない。表示外の失敗窓を再取得しない原因と V1-5c の対応は同節を参照。修正後の実機確認は未確認。
- 証拠の所在: 上記は STATUS / tasks に残る報告とスクショの記録を根拠とする。スクショ本体のリポジトリ内パスは記録にないため、ここでは画像を再照合したとは扱わない。
- 未確認: 再起動後のキャッシュ即表示・ログイン保持、通常起動後の最新化、3タブそれぞれの表示内容の網羅的照合、通信復帰後の再試行成功、今すぐ同期との連打、V1-5b の初期月と V1-5c 修正後の実操作。QC-06 のスクロールの滑らかさは静止画では判定できず、ユーザー判定は未受領。
- AI判定: 上記の限定した実機事実は確認記録あり。QC-11 全体の完了判定は保留。人判定: 上記報告の範囲のみ。未確認項目と最終受理はユーザー確認待ち。

### V2-2 作成フォーム（2026-11-22、Codex）
- 固定ケース: EventDraftTest（終日の排他終了日・複数日、時間指定、端末TZ/DST、色の有無、書き込み権限、エラー分類）。
- UI: ScreenshotTest.eventEditor_create の基準は app/src/test/screenshots/event_editor_create.png。eventEditor_failureKeepsInputAndRetries で失敗後の入力保持と同じ内容の再試行を確認する。
- 一次判定: 360×800dp の出力画像でタイトル・開始/終了・終日・カレンダー・色・場所・説明が欠けず表示されることを確認。白い本文と黒いヘッダーは既存画面のトーンに合わせた。
- 独立レビュー: 月表示の状態保持、Surface による背面入力遮断の指摘を修正・再確認済み。
- ユーザーの見た目判定は受理待ち。API 実サーバー登録・Web 一致・端末操作感は未確認（QC-12 / V2-5）。

### V2-3 編集画面の固定ケース（2026-11-22）
- `ScreenshotTest.eventEditor_edit`: タイトル・開始終了・終日・カレンダー・色・場所・説明の初期表示。基準: `app/src/test/screenshots/event_editor_edit.png`。一次目視で全項目と保存ボタンが表示され、重なりなし。ユーザー受理待ち。
- `eventEditor_readOnlyCannotSave`: 読み取り専用詳細の保存禁止。
- 実サーバー更新・繰り返し例外・カレンダー移動とWeb照合は QC-12 で実機確認待ち。

### V2-4 削除の一次確認（2026-11-23 / Codex）
- 固定ケース: EventEditTest の削除ID（単体／インスタンス／シリーズ）・権限／未確認禁止。ScreenshotTest の確認前0回、キャンセル0回、範囲選択して確認後1回、読取専用で削除ボタンなし。
- 証拠: `app/src/test/screenshots/event_editor_edit.png`、`event_delete_confirmation.png`。一次目視で削除ボタン・予定タイトル・不可逆の警告・範囲選択・確認／キャンセルの表示を確認。
- 実サーバー／Web照合・端末の操作感は QC-12 / V2-5 へ。ユーザーの見た目判定は受理待ち。

### QC-12 v2 書き込み対応（2026-11-23）
- 対象: V2-1〜V2-4・V2-6 統合済み main からの `codex/v25-converge`。文書収束のみ。仕様は [REQUIREMENTS.md §8](../REQUIREMENTS.md#8-データ連携v2読み書き対応)。

#### エージェント側の証拠（実機とは別）
- 各タスクの実施・統合記録の正本は [v2 tasks.md](../changes/2026-11-22-v2-write-support/tasks.md)。以下はその検証範囲と参照先であり、本タスクで実 API を操作した記録ではない。
- V2-1: CalendarAuthTest 4件（要求2スコープ・同意状態）、FetchFailureTest（401/403 等）。check.sh 成功記録。Muse レビュー `work/v21/muse-review-63fbbb2.md`（受理可）。
- V2-2: EventDraftTest（終日排他終了日・複数日・端末TZ/DST・色・権限・エラー）、ScreenshotTest.eventEditor_create / eventEditor_failureKeepsInputAndRetries。基準 `app/src/test/screenshots/event_editor_create.png`、全項目表示の一次目視・入力保持確認は本書 V2-2 節。Muse レビュー `work/v22/muse-review-14c1cce.md`（受理可）。
- V2-3: EventEditTest 3件（日時・色・場所説明・繰り返しID・未編集項目保持）、ScreenshotTest 12件の成功記録。編集基準 `app/src/test/screenshots/event_editor_edit.png` と eventEditor_readOnlyCannotSave。一次目視は本書 V2-3 節。Muse レビュー `work/v23/muse-review-89b8bf1.md`（シリーズ編集と move 応答喪失の2制約を切り分け、条件つき受理可）。
- V2-4: EventEditTest（削除ID、権限・未確認・ID不明の禁止）、ScreenshotTest（確認前0回・キャンセル0回・確認後1回、読取専用ボタンなし）。基準 `app/src/test/screenshots/event_delete_confirmation.png` と編集基準、一次目視は本書 V2-4 節。画面外キャッシュ残存の修正・独立再確認は tasks の記録を参照。Muse レビュー `work/v24/muse-review-a251f1c.md`（受理可）。
- V2-6: CalendarVisibilityPreferencesTest 3件（保存→再生成→復元、ONへの復帰、新規・消滅ID、アカウント分離・認証消去からの独立）、check.sh 成功記録。Muse レビュー `work/v26/muse-review-d1d2467.md`（受理可）。
- `work/` のレビュー記録は `git add -f` で Git 管理下に置かれている（git ls-files work/ で確認できる）。

- V2-5 今回の検証: 本体 scripts/env.sh を source して ./scripts/check.sh 成功（assembleDebug / testDebugUnitTest / lintDebug OK、ログ `/tmp/v25-check.log`）。共有 Gradle キャッシュ書込は権限拡張で実行。別 Codex エージェントが仕様・実装・文書差分を照合し修正必須の指摘なし。git diff --check 成功。

#### 実機照合（すべて未確認）
- 前提を記録する: 配布版・commit、端末・文字倍率、対象期間・タイムゾーン、照合時点。公開記録には新たな個人情報を転記しない。
- 再同意後の読み取り継続: 両スコープへ再同意し、一覧・既存予定の取得、再試行・再ログイン経路が機能すること。未確認。
- 作成: 時間指定・終日（単日／複数日）の登録後、Web とタイトル・開始終了・所属カレンダー・色・場所・説明、アプリ再取得とキャッシュが一致すること。未確認。
- 編集: 同項目、色なし、未編集項目の保持、カレンダー移動、繰り返しのこの回のみを Web と照合する。競合時のエラーと入力保持、読取専用の詳細のみ・保存不可、シリーズ編集は後続の QC-13 で確認する。未確認。
- 削除: 確認前・キャンセルでは消えず、確認後の単体／この回／シリーズの対象範囲が Web・再取得・キャッシュで一致すること（画面外の予定も含む）。読取専用で削除不可、失敗後の再試行にも確認があること。未確認。
- タブ固定: OFF にして再起動し、同一アカウントの選択と表示内容が維持され、ONに戻す操作も保存されること。未確認。
- UI 最終判定・タップ応答・遷移・スクロールの体感: ユーザー判定未受領、受理待ち。
- AI判定: 既存の自動検証・一次目視の記録あり。実 API／Web 一致を示す証拠は未取得。人判定: 未確認・受理待ち。**QC-12 全体の判定は実機照合が済むまで保留**。


### QC-13 シリーズ編集（2026-11-23）
- 対象: `codex/series-edit`、SE-1 実装 `63ada2f` と SE-2 文書収束。仕様は [REQUIREMENTS.md §8.1](../REQUIREMENTS.md#81-作成編集削除)、変更の決定事項と実装記録は [series-edit tasks.md](../changes/2026-11-23-series-edit/tasks.md) と同フォルダの proposal.md。

#### エージェント側の証拠（実機とは別）
- EventEditTest: `editScopeTargetsMasterOrOriginalInstance` で単体／マスターの保存対象 ID、`seriesUpdateUsesMasterDatesAndPreservesRecurrence` でマスター日時の利用、recurrence・通知・ETag の保持を固定。既存ケースでインスタンスの初期値、未編集の参加者等の保持も確認する。実 API への通信を検証するテストではない。
- ScreenshotTest: `eventEditor_recurringScope` で既定の「この予定のみ」、範囲切替、等値 draft でも入力が初期化されることを固定。基準は `app/src/test/screenshots/event_editor_recurring_scope.png`。Muse の目視照合・ユーザーの最終画面判定は受理待ち。
- SE-2 のローカル検証（2026-11-23）: 本体 `scripts/env.sh` を source して `./scripts/check.sh` 成功（assembleDebug / testDebugUnitTest / lintDebug OK、ログ `/tmp/se2-check.log`）。共有 Gradle キャッシュ書き込みのため権限拡張して実行。EventEditTest 6件・ScreenshotTest 14件は失敗0・エラー0・スキップ0。`git diff --check` 成功。
- ブランチ CI: SE-1 `63ada2f` の [Build APK run 45178854097](https://github.com/sgupge2663/musecal/actions/runs/45178854097) は失敗。ログで MavenArtifactFetcher の依存取得時の IOException を確認（102 tests、21 failed、1 skipped）。ローカル成功とは別に CI は未通過とする。SE-2 `3e00980` の [run 45179396735](https://github.com/sgupge2663/musecal/actions/runs/45179396735) は実行中。証拠追記後の最終コミットもブランチ CI の確認対象。実サーバー更新・Web 一致・端末の操作感を示す証拠とは区別する。

#### 実機照合（すべて未確認）
- 前提: 配布版・commit、端末・文字倍率、対象期間・タイムゾーン、照合時点を記録する。公開記録には新たな個人情報を転記しない。
- 繰り返し予定を開き、既定が「この予定のみ」であること。その回だけの編集が他の回に影響せず、インスタンスのカレンダー移動が無効であること。未確認。
- 「すべての予定」に切り替えるとマスターのフィールド・日時が表示され、タイトル・日時・色・場所・説明の変更が Google カレンダー Web のシリーズに反映されること。時間指定・終日で確認し、recurrence と未編集項目が保持されること。未確認。
- シリーズを別の書き込み可能カレンダーへ移動し、Web とアプリの再取得・キャッシュが一致すること。画面外の取得済み週にも古いシリーズが残らないこと。未確認。
- 個別に例外編集したインスタンスがシリーズ編集で上書きされないこと。RRULE 編集・「この予定以降」の分割が操作対象にないこと。未確認。
- マスター取得失敗時にエラーが表示され、保存・削除できず書き込みが発生しないこと。読み取り専用は編集不可、競合時は上書きせず入力と再試行経路を保持すること。未確認。
- 移動成功後の更新失敗は移動先から再試行できること。move 応答喪失には自動復旧がなく、再取得して移動先から開き直す経路を確認すること。未確認。
- 範囲切替・保存時のタップ応答、遷移、スクロールの体感と UI 最終判定: 未確認・受理待ち。
- AI判定: 自動検証の範囲は上記のとおり。実 API／Web 一致は未確認。人判定: 未確認・受理待ち。**QC-13 全体の判定は実機確認待ち**。

### QC-14 デザイン刷新と起動性能（2026-12-01）

対象は main の `cb1eca7` に統合済みの PF-1（PR #9）、DS-1（#10）、グリッド文字切れ修正（#11）、DS-2（#12）。実装の根拠は [デザイン刷新の実装記録](../changes/2026-12-01-design-refresh/tasks.md)。

#### エージェント側の証拠

- 起動経路をコードと回帰テストで確認済み。キャッシュがある場合は予定入りグリッドのレイアウト後に認可を開始する。回帰テストは認可保留中の月・タブ・鮮度表示、認可失敗時の予定と鮮度の保持、初回認可の重複防止を確認する。
- Roborazzi 基準を確認済み。`app/src/test/screenshots/` に月表示・日ポップアップ・新規作成画面のライト／ダークを収録。PR #11 で予定文字の行高を 12sp から 16sp へ変更し、`month_view.png`、`month_view_dark.png`、`fetch_error_cached.png` を更新した。月の6週間表示と予定帯、日付・件数・「閉じる」の配置、編集画面の見出しと保存操作を両テーマの基準画像で目視確認した。
- DS-1 のコントラスト計算を確認済み。主要 UI の文字・背景17組の最小値はライト 6.38:1、ダーク 7.41:1。グリッドの時間指定の単日予定は、標準11色に §6 の `textShade` を適用し、当月／前後月のセル背景と比較した計算で、ライト最小 1.62:1（前後月のバナナ）、ダーク最小 5.03:1（前後月のトマト）。ライトの基準未達は §9 の既知の制約。
- DS-3 の作業ツリーで `scripts/env.sh` を読み込んで `scripts/check.sh` を実行し、`assembleDebug`、`testDebugUnitTest`、`lintDebug` が成功。単体テスト116件（失敗・エラー0件、既存スキップ1件）。Roborazzi verify は基準画像12枚すべて一致。結果は `app/build/test-results/` と `app/build/reports/` に出力。

#### 実機確認（すべて未確認・受理待ち）

| 確認項目 | 操作と判定基準 |
| --- | --- |
| 見た目（ライト／ダーク） | 端末のテーマを切り替え、月表示・日ポップアップ・編集画面を開く。両テーマで文字と背景、見出しと操作、今日と選択日を区別しやすいかを確認し、各テーマのスクリーンショットと所見を残す。 |
| モーションの心地よさ | 縦スクロールと前後月・「今日」、日ポップアップと編集画面の開閉、タブ切替・ボタン押下・同期や保存を操作し、引っかかり、タップ応答、遷移の自然さを確認する。端末の「アニメーションを削除」でも月送りと画面切替が即時になるかを確認する。 |
| 起動時間（秒） | サインイン済みで当月の予定をキャッシュした端末で、プロセス停止後にアプリアイコンを押してから予定入りの当月グリッドが見えるまでを同じ条件で複数回測る。端末・ビルド・各回の秒数を記録し、PF-1 前の実機 4〜5 秒と目標 2〜2.5 秒に照らす。 |
| グリッドの予定文字 | 両テーマで時間指定予定のタイトルの上下が欠けず、隣の行に重ならないかを確認する。予定が密な日や端末の文字拡大時も確認し、ライトでコントラストが低いパレット色を含めて読めるかを判定する。 |

AI 一次判定は基準画像と照合できる静止画、および上記の計算・コード・自動テストの範囲。QC-14 用の CI エミュレータ証拠は未取得。**人判定は全項目未確認・受理待ち。**

# タスク: Issues 運用の導入

- [x] IS-1 受け箱と運用ルールの設置（Muse 実装、Muse レビュー扱い＝ユーザー承認済みの設計の実装）
  - 内容: Issue フォーム2種（バグ/要望、軽い形）+ 空白 Issue の許可、PR テンプレ（Closes # の行）、AGENTS.md に「Issue 運用」節、ラベル agent-ready / 要判断
  - 完了条件: 上記が main に入り、ラベルが作成されている
  - 検証方法: gh でラベルとテンプレを確認
- [x] IS-2 パイロット起票と最初のキュー処理
  - 内容: 機能拡張（changes/2026-12-01-feature-expansion）の親 Issue と、FE-1 の agent-ready Issue を Muse が起票し、FE-1 をキュー処理の最初の1件として回す
  - 完了条件: Issue が立ち、FE-1 の PR が Closes #N で統合される
  - 検証方法: Issue と PR のリンクを確認
- [x] IS-3 Issue の見張り
  - 内容: 新規 Issue と agent-ready キューの変化を検知して Muse を起こす hook を置く
  - 完了条件: テスト Issue で検知→報告が通しで確認できる
  - 検証方法: テスト Issue の起票と後片付け
- [ ] IS-4 有効性の見直し
  - 内容: 数件のサイクル後に、処理件数・手戻り・ユーザーの負担感を集計し、続行/修正を提案する
  - 完了条件: ユーザーへ報告済み
  - 検証方法: Issue/PR の実績から集計

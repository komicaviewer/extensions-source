# NewsHub 官方 Extensions 維運原始碼

本 repository 是 NewsHub 官方 extensions 的維運 monorepo，包含官方 Source 實作、十個 APK bundle、發佈 catalog、審核過的 network policies 與 production publication automation。它不是第三方 extension starter，也不應被 fork 後直接當成第三方 repository 範本；第三方開發者應使用 NewsHub 文件所指向的獨立 starter 與 repository generator。

## 架構

目前 release 包含十個可安裝 APK 與十六個 Sources。每個 Source 都在自己的 Android isolated-process service 中執行。Extension APK 不宣告任何 permission；network 與 authentication capabilities 由 NewsHub host 透過 Source-scoped Binder broker 提供。

[`release-catalog.json`](release-catalog.json) 是發布流程的唯一事實來源，包含每個 Source 的 module、ID、class、test task、所屬 APK、Gradle build task、APK output、package、build-only release metadata、artifact filename 與 producer-side icon asset。

Catalog validator 也要求 `settings.gradle.kts` 中每個 `:src` module 都必須註冊，避免新增 module 被 CI 靜默漏掉。

```text
twocat-komica ─┐
sora-komica ───┤
akraft ────────┤
nagatoyuki ────┼─→ komica.apk（5 個 Sources）
wtako ─────────┘

twocat-komica2 ─┐
sora-komica2 ───┼─→ komica2.apk（3 個 Sources）
zawarudo-komica2┘

gamer ────────────→ gamer.apk（1 個 Source）
hackernews ───────→ hackernews.apk（1 個 Source）
eyny-source ──────→ eyny.apk（1 個 Source）
mobile01 ─────────→ mobile01.apk（1 個 Source）
nmbxd ────────────→ nmbxd.apk（1 個 Source）
ptt ──────────────→ ptt.apk（1 個 Source）
twochan ──────────→ twochan.apk（1 個 Source）
fivech ───────────→ fivech.apk（1 個 Source）
```

| Module | 類型 | 職責 |
|---|---|---|
| `src/twocat-komica` | Android library | Twocat Komica Source |
| `src/sora-komica` | Android library | Sora Komica Source |
| `src/akraft` | Android library | Akraft Source |
| `src/nagatoyuki` | Android library | Nagatoyuki Source |
| `src/wtako` | Android library | Wtako Source |
| `src/twocat-komica2` | Android library | Twocat Komica2 Source |
| `src/sora-komica2` | Android library | Sora Komica2 Source |
| `src/zawarudo-komica2` | Android library | Zawarudo Komica2 Source |
| `src/komica` | Android application | 包含五個 isolated Source services 的 Komica bundle |
| `src/komica2` | Android application | 包含三個 isolated Source services 的 Komica2 bundle |
| `src/gamer` | Android application | Gamer isolated Source service |
| `src/hackernews` | Android application | Hacker News isolated Source service |
| `src/eyny-source` | Android library | 支援分頁文章的 EYNY 伊莉討論區 Source |
| `src/eyny` | Android application | EYNY isolated Source service |
| `src/mobile01-source` | Android library | 支援分頁文章的 Mobile01 Source |
| `src/mobile01` | Android application | Mobile01 isolated Source service |
| `src/nmbxd` | Android application | X岛 isolated Source service，可選 WebCookie 登入 |
| `src/ptt` | Android application | PTT isolated Source service |
| `src/twochan` | Android application | 2chan（ふたば）isolated Source service |
| `src/fivech` | Android application | 5ch／BBSPINK isolated Source service |

Parser 直接使用 `extension-api` models。不使用共用 Komica parser，也沒有中間層 `KPost`／`KParagraph` model；各網站專屬 parsing code 保留在對應 Source library。

PTT 會把每篇文章保留為 `Post`，推文保留為 `Comment`。內部 page-shaped result（`posts` 加 `nextPageToken`）刻意與目前的 `Thread` adapter 分開，以便未來採用 host `ThreadPage` contract 時不改變 parsing semantics。

每個 Source ID 只能屬於一個 release APK。Source 在 APK 間移動時必須保留 ID，確保 subscriptions 與 cached board references 仍有效。

## Isolated Source service contract

每個 Source 必須有且只有一個 exported Service。Service 只能由 NewsHub signature permission 呼叫，並在獨立 UID 下執行：

```xml
<service
    android:name=".ExampleExtensionService"
    android:exported="true"
    android:isolatedProcess="true"
    android:permission="${newshubBindPermission}"
    android:process=":source_example">
    <intent-filter>
        <action android:name="com.twkevinzhang.newshub.extension.SERVICE" />
    </intent-filter>
    <meta-data android:name="newshub.extension.protocol" android:value="5" />
    <meta-data android:name="newshub.extension.source_id" android:value="example" />
    <meta-data android:name="newshub.extension.source_name" android:value="Example" />
    <meta-data android:name="newshub.extension.source_lang" android:value="en" />
    <meta-data android:name="newshub.extension.source_base_url" android:value="https://example.com" />
</service>
```

禁止使用舊 application marker `assets/newshub-extension.json`、`PathClassLoader` 或 extension direct networking。驗證流程會把 service metadata 與 `release-metadata/` 比對，拒絕任何 APK permission，也拒絕仍包含 legacy registry asset 的 APK。

Protocol v2 的 runtime descriptor 由 `IsolatedSourceService` 在執行時從 `Source` 產生，包括 UI flags、登入描述與 WebView User-Agent。Manifest 不得宣告 `needs_login`、`login_url` 或 `login_hosts` 等 legacy login metadata；`AuthenticatedSource.authSpec` 與 `WebLoginUserAgentProvider` 才是唯一來源。

## 新增 Source

1. 將實作加入適當的 Android Source module。
2. 直接回傳 `extension-api` 的 `ThreadSummary`、`Thread`、`Post` 與 `Paragraph`；網站專屬中間 model 必須是 `internal`。
3. 新增 `IsolatedSourceService` wrapper，並在所屬 bundle manifest 加入完整 service declaration。
4. 在該 module 的一般 `test` source set 加入 parser 與 request tests。
5. 在 `release-catalog.json` 登記 Source 與所屬 release data。不得在 build configuration 或 validator code 另建 Source/APK 清單；publishing、Gradle、output、metadata 與 icon 資訊都必須由 catalog 衍生。
6. 執行 `python3 scripts/release_catalog.py validate` 與 `python3 scripts/validate_source_manifests.py`。驗證器會拒絕 metadata/service mismatch、permissions、重複 ID/class、缺少 assets/projects，以及未登記到 catalog 的 Gradle modules。

## 在測試機安裝 dev extension

NewsHub dev App（`com.twkevinzhang.newshub.debug`）只載入以 `-PnewshubEnv=dev` 建置的 extension。未帶此參數時預設為 `prod`，`Debug` build 也一樣，dev App 會以 `Source service must require …debug.permission.BIND_EXTENSION` 拒絕載入。

```bash
./gradlew -PnewshubEnv=dev :src:<套件>:installDebug
```

`<套件>` 是 APK 套件的目錄名稱，例如 `komica`、`gamer`。使用 Android Studio Run 時，在 Settings → Build, Execution, Deployment → Compiler → Command-line Options 加上 `-PnewshubEnv=dev`。

只需使用已發布的 dev 版本時，直接從 dev App 的套件市集安裝。

## 建置

```bash
python3 scripts/release_catalog.py validate
python3 scripts/validate_source_manifests.py
python3 -m unittest discover -s scripts -p 'test_*.py'
NEWSHUB_API_CHECKOUT=/absolute/path/to/pinned/NewsHub
"$NEWSHUB_API_CHECKOUT/gradlew" -p "$NEWSHUB_API_CHECKOUT" \
  --no-daemon :extension-api:assembleDebug
./gradlew -PnewshubDir="$NEWSHUB_API_CHECKOUT" \
  $(python3 scripts/release_catalog.py gradle-tasks)
```

NewsHub checkout 與 JitPack dependency 必須固定為 commit `bd912a47c4f15aeb29a71609456f7b6c55ba5f2c`。此版本包含 com.twkevinzhang package 命名、看板目錄情境世代、依 Host package 區分的綁定權限、protocol v5 runtime descriptor（defaultTimelineImage、defaultDetailImage，移除 alwaysUseRawImage）、Host policy v2、typed access failure 、accepted artifact compatibility window 、in-app WebView 頁面請求（getWebPageRequest）與錨點式貼文留言 continuation（Post.commentContinuations、CommentContinuation.anchorCommentId／side）、留言表態（Comment.reaction）；candidate、publish 與本機非 override 建置必須使用同一個 exact SHA。

## 使用 GCP Cloud Build 發布

本 repository 不使用 GitHub Actions。合併進 `main` 就是發布：`cloudbuild/publish.yaml` 比對各套件的 `versionCode` 與市場 `index.json`，只建置、簽署升版的套件，其餘沿用市場現有的 APK，簽章後的 metadata 一律涵蓋全部套件。最後以短效 GitHub App installation token 建立並精確 head squash-merge distribution PR。

- 沒有套件升版就直接結束。改了程式但沒升版**不會發布，也不會跑測試**；共用模組的修改要把受影響的套件都升版。
- 市場沒有的套件視為升版；`versionCode` 倒退會失敗。
- 只發布 `main` 最新的 commit：舊的建置開頭與開 PR 前各查一次，落後就結束，由新的建置接手。commit 訊息不要帶 `[skip ci]`，否則沒有建置接手。續簽遇到 `main` 前進會直接失敗，重跑即可。
- 網路政策有變時，destination 的政策要先合併，否則建置失敗。
- 失敗不會主動通知。
- 建置固定 `E2_STANDARD_2`、有限 timeout、`CLOUD_LOGGING_ONLY`，不自動重試。

**簽章續期要手動做。** 市場的 TUF timestamp 有效期 90 天，每次發布或續簽才延長；過期後發布流程驗不過現有 metadata，無法自行恢復。不建置任何 APK、只重簽 metadata：

```bash
gcloud builds triggers run newshub-extension-ops-publish --project=analog-marking-505217-n3 --region=asia-east1 --branch=main --substitutions=_RENEW_ONLY=true
```

到期日在市場的 [`metadata/timestamp.json`](https://github.com/komicaviewer/extensions/blob/main/metadata/timestamp.json)。

Trigger、服務帳號與 secrets 直接以 `gcloud` 管理，沒有 IaC。名稱保留歷史前綴 `newshub-extension-ops-`（secret 無法改名），以下都不可刪除：

- `publisher-signing-bundle`、`newshub-app-signing-bundle`、四把 `tuf-*-key`
- `ops-bundle`：名稱像維運用，實際是 NewsHub App 發版建立 GitHub Release 的憑證
- `github-github-oauthtoken-915f9c`：Cloud Build 連接 GitHub 的授權
- Artifact Registry `newshub-extension-ops-runtime`、state 與 build-logs bucket

建置映像的定義在 `builders/`，以 `cloudbuild/bootstrap-builders.yaml` 重建；映像以 digest 固定，更新後要改 trigger 的 `_OPS_BUILDER_IMAGE`／`_ANDROID_BUILDER_IMAGE`。

簽署流程拆成十個 Cloud Build steps。每個 step 只取得該 bundle 的 `SIGNING_KEY_B64`、`KEY_STORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD` 與 `SIGNING_CERT_SHA256`。Unsigned build 不取得 signing 或 GitHub credential。專用 publisher service account 可讀取這些 secrets，因此絕對不能供 PR build 使用。

Repository 沒有全域 APK certificate；signed repository metadata 會把每個 package 綁定到穩定的 `lineageRootSha256` 與目前接受的 `apkSignerPins`。

`release-catalog.json` 也定義每個 isolated service class、protocol、精確 network hosts、具名 host capabilities 與 canonical `SourceNetworkPolicy` SHA-256。Signed targets metadata 會把這些值綁定到 package 與 Source ID。

本機 emulator E2E 可使用 `scripts/generate_test_trust_fixture.py` 建立新的 P-256 root/targets/snapshot/timestamp keys、以 threshold 簽署 versioned metadata，並把十個 package-signed APK 複製到 `targets/apk/`。這些 private keys 與 APK signer keystores 都是暫時 test fixtures，禁止 commit。

在維運者建立十個互相獨立、受保護的 package signing environments 與 offline TUF role keys 前，production 必須維持 fail-closed。Embedded `metadata/root.json` bytes 必須經審核後原封不動複製到 NewsHub client trust resource，之後才能讓對應 remote metadata 可存取；不得使用 legacy global certificate 或 unversioned metadata fallback。

## 發布准入規則

Publication 採 fail-closed。修改 destination checkout 前，admission validation 必須確認：

- APK／Source 集合與 catalog 完整一致。
- Service metadata 與 bytecode ownership 精確一致。
- `index.json` 與 `index.min.json` 語意相等。
- 所有 referenced APK/icon 都存在。
- SHA-256、package、version 與 signing certificate 完整正確。
- 與原始 destination `main` indexes 比較，拒絕 version rollback、同版本 APK replacement，以及未授權的 package/Source deletion。

Generator 只在 staging tree 工作；publication replacement 失敗時會回復 managed paths。

Cloud Build 絕不直接 push destination `main`。它會 push 隔離的 `automation/extensions-cloudbuild-<build-id>` candidate branch，只 stage `apk/`、`icon/`、`index.json` 與 `index.min.json` allowlist，建立 PR，並在本機 admission 與 destination branch protection 都允許後，才 exact-head squash-merge。

禁止直接 publication push。GitHub App private key 只交換一次 installation token，且 token 剩餘有效期不得超過 65 分鐘。Token request 的 repository scope 只包含 `extensions`，權限僅限 repository contents 與 pull requests write。

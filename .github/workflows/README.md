# 節拍閃光燈 BeatFlash

用麥克風聽手機正在播放的音樂，偵測低頻節拍（鼓、貝斯），每個重拍閃一下閃光燈。

## 取得 APK（手機即可操作）

1. 到 github.com 建立一個新的 repository（Private 也可以）。
2. 把這個資料夾的所有檔案上傳到 repository（包含隱藏的 `.github` 資料夾）。
3. 到 repository 的 **Actions** 頁面，等「Build APK」跑完（約 3~5 分鐘）。
4. 點進那次執行紀錄，最下方 **Artifacts** 下載 `BeatFlash-apk`，解壓縮得到 `app-debug.apk`。
5. 在手機開啟 APK 安裝（需允許「安裝未知來源應用程式」）。

## 使用方式

1. 開啟 App，按「開始」，允許麥克風與通知權限。
2. 切到音樂 App 播放，手機音量開大一點（App 是靠麥克風聽，不是直接讀取音訊）。
3. 回來調整靈敏度。耳機模式下麥克風聽不到聲音，要用喇叭播放。

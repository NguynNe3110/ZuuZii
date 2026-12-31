# Phát hành Android

1. Merge PR từ dev vào main. Chờ Android CI của đúng commit trên main thành công. Không có APK/AAB ở bước này.
2. Chuyển sang main sạch và chạy `git pull --ff-only origin main`. Cần GitHub CLI đăng nhập tài khoản quản trị. Dùng PowerShell từ thư mục gốc, chọn **một** bản và thay số phiên bản. Với Windows PowerShell có thể thêm `-WhatIf` để chỉ kiểm tra.

   ```powershell
   .\scripts\Publish-ReleaseTag.ps1 -Edition free -Version 1.9.1
   .\scripts\Publish-ReleaseTag.ps1 -Edition premium -Version 1.9.1
   ```

3. Mỗi tag chỉ ký một bản. Ví dụ `free-v1.9.1` tạo versionName 1.9.1 và versionCode 1009001 theo công thức major × 1000000 + minor × 1000 + patch. Major từ 1, minor và patch 0–999, tối đa 2100.0.0. Luôn tăng phiên bản theo từng package. Script kiểm tra phiên bản cũ trên Git, chưa truy vấn Play.
4. Tag phát hành không cho sửa hoặc xóa. Nếu CI đang chạy, workflow chờ tối đa 10 phút. Nếu CI chưa xong hoặc thiếu cấu hình, sửa nguyên nhân, kiểm tra main vẫn ở commit này rồi chạy lại workflow đã lỗi. Nếu phải thay mã, dùng tag mới sau khi merge. GitHub chỉ kiểm tra commit, script trên máy kiểm tra thêm tên nhánh.
5. Mở Actions → Android release → Artifacts, tải và giải nén lớp ZIP bên ngoài trong vòng 30 ngày. Trên máy giữ khóa, dùng Git for Windows và PowerShell để mở file bên trong.

   ```powershell
   .\scripts\Open-ReleaseArtifact.ps1 -Path "$HOME\Downloads\ShipGoal-free-v1.9.1.zip.gpg"
   ```

6. ZIP thu được chứa APK, AAB, SHA256SUMS, build.txt và mapping nếu có. Thứ tự các dòng build.txt là package, versionName, versionCode, commit và SHA-256 chứng chỉ upload. Lưu bản sao an toàn để dùng khi phát hành. Workflow dừng ở artifact, chưa gửi lên Google Play.

## Cấu hình

- Mỗi environment `release-free` hoặc `release-premium` chỉ nhận tag tương ứng. Ba secret gồm UPLOAD_KEYSTORE_BASE64, UPLOAD_PASSWORD, ARTIFACT_PASSWORD. Biến UPLOAD_CERT_SHA256 là SHA-256 viết hoa của chứng chỉ DER. Alias khóa PKCS12 là upload.
- Khi bật đăng nhập Google, đặt biến Actions SHIPGOAL_GOOGLE_WEB_CLIENT_ID. Bản có cấu hình Google sẽ chặn ký nếu thiếu biến.
- Máy tạo khóa giữ file .p12, chứng chỉ .der và mật khẩu .dpapi trong `%USERPROFILE%\.shipgoal\upload-keys`. DPAPI gắn với tài khoản Windows và máy hiện tại. Sao lưu keystore cùng mật khẩu ký và mật khẩu artifact vào kho bảo mật độc lập trước khi cài lại máy. Chỉ sao chép file .dpapi sang máy khác sẽ không đủ. GitHub Secrets không cho đọc lại giá trị.
- Không tạo tag trên mã chưa rà soát. Kiểm tra workflow và Gradle trước khi ký. Không đưa private key, mật khẩu hoặc bản giải mã vào Git.

# Hướng dẫn kiểm thử U2 - Cập nhật thông tin tài khoản

Tài liệu này hướng dẫn chạy ứng dụng và kiểm tra U2 bằng giao diện, bao gồm cả trường hợp cập nhật thành công, email trùng và dữ liệu được lưu qua lần đăng nhập sau. Chức năng hồ sơ dùng dữ liệu PostgreSQL qua TCP; không dùng dữ liệu mẫu làm kết quả thay thế.

## 1. Chuẩn bị môi trường

Yêu cầu: JDK 25, Maven 3.9 trở lên và Docker Desktop đang chạy.

1. Tại thư mục gốc repository, tạo cấu hình local nếu chưa có:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Sửa `.env` bằng thông tin local của bạn. Không commit file này và không gửi mật khẩu DB cho người khác.
3. Khởi động PostgreSQL và bước khởi tạo schema/seed:

   ```powershell
   docker compose up -d
   docker compose ps -a
   docker compose logs db-init
   ```

   Chỉ tiếp tục khi PostgreSQL healthy và `db-init` hoàn tất thành công. Nếu DB đã có bảng, Compose sẽ không tự sửa hoặc nâng cấp schema; không xóa volume hoặc chạy lại schema trên dữ liệu đang dùng nếu chưa được nhóm đồng ý.
4. Build và chạy toàn bộ kiểm thử:

   ```powershell
   mvn clean verify
   ```

   Kiểm tra dòng `BUILD SUCCESS`. Nếu log báo các bài kiểm thử repository bị `Skipped` vì không kết nối được PostgreSQL, build đó **chưa xác nhận** kiểm thử lưu dữ liệu thật; kiểm tra Docker, `.env`, cổng `55432`, rồi chạy lại.

## 2. Chạy ứng dụng

Mở hai terminal tại thư mục gốc repository.

**Terminal 1 - Server:**

```powershell
java -jar server\target\server.jar
```

Chờ log cho biết TCP server đang lắng nghe, mặc định cổng `5050`. Giữ terminal này mở.

**Terminal 2 - User Client:**

```powershell
java -jar user-client\target\user.jar
```

Client mặc định kết nối `localhost:5050`. Nếu đổi host/cổng, cập nhật `client.properties` cho client và `CHAT_SERVER_PORT` trong cấu hình server cho khớp.

## 3. Tạo dữ liệu kiểm thử

Trong User Client, đăng ký hai tài khoản riêng biệt, gọi là **A** và **B**:

- Dùng username chỉ gồm chữ, số hoặc `_`, dài 3-30 ký tự.
- Dùng email khác nhau, chưa được tài khoản khác sử dụng.
- Dùng mật khẩu tối thiểu 8 ký tự và ngày sinh trong quá khứ.
- Ghi lại username, mật khẩu và email của A/B ở nơi riêng tư; không đưa thông tin thật hoặc mật khẩu vào Git.

Nếu dùng seed data thay cho đăng ký, chỉ dùng tài khoản/mật khẩu seed đã được nhóm cung cấp. Không giả định thông tin đăng nhập mặc định.

## 4. Kiểm thử bằng giao diện

### A. Đọc hồ sơ hiện tại

1. Đăng nhập bằng tài khoản A.
2. Mở **Profile**.
3. Chờ thông báo **Profile loaded from server.**
4. Đối chiếu tên, email, địa chỉ, ngày sinh và giới tính với dữ liệu đã đăng ký. Username phải chỉ đọc.

**Đạt:** các trường hiển thị giá trị tài khoản A từ server, không phải thông tin mẫu như “Alex Morgan”.

### B. Cập nhật hợp lệ và lưu bền vững

1. Sửa tên, địa chỉ, ngày sinh và giới tính; dùng email mới chưa thuộc tài khoản nào. Ngày nhập theo `YYYY-MM-DD`; giới tính nhận `MALE`, `FEMALE`, `OTHER` hoặc `Not specified`.
2. Bấm **Save Changes** và chờ **Profile updated successfully.**
3. Chuyển sang màn hình khác rồi mở lại **Profile**. Kiểm tra các giá trị đã sửa vẫn còn và thông báo tải hồ sơ thành công xuất hiện.
4. Đăng xuất, đăng nhập lại A, mở **Profile** lần nữa.

**Đạt:** sau khi mở lại hoặc đăng nhập lại, dữ liệu mới được tải lại từ server và vẫn còn.

### C. Email đã thuộc tài khoản khác

1. Đăng nhập A và mở **Profile**.
2. Đổi email thành email của B; có thể viết hoa/thường khác để kiểm tra so sánh không phân biệt hoa thường.
3. Bấm **Save Changes**.
4. Xác nhận server báo **Email already exists** và không lưu các trường khác trong lần gửi đó.
5. Mở lại **Profile** hoặc đăng nhập lại A để xác nhận dữ liệu trước lỗi vẫn nguyên vẹn.

**Đạt:** nhận lỗi `ALREADY_EXISTS`; hồ sơ A không bị cập nhật một phần.

### D. Các trường hợp dữ liệu sai

- Thử email sai định dạng, ngày không đúng `YYYY-MM-DD`, ngày sinh hôm nay/tương lai hoặc giới tính ngoài danh sách.
- Xác nhận client không báo lưu thành công. Với dữ liệu hợp lệ về định dạng nhưng email bị trùng, server phải trả lỗi như mục C.
- Sau mỗi lỗi, tải lại hồ sơ để xác nhận dữ liệu trong DB không bị đổi.
- Thử nút **Cancel** sau khi sửa nhưng chưa lưu; các trường phải trở về dữ liệu hồ sơ đã tải gần nhất.

## 5. Kiểm tra PostgreSQL (không bắt buộc)

Để xác nhận trực tiếp giá trị đã lưu, chạy truy vấn chỉ đọc sau khi thay username bằng tài khoản thử nghiệm:

```powershell
docker compose exec postgres psql -U chat_app -d chat_system -c "SELECT username, email, full_name, address, date_of_birth, gender FROM users WHERE username = 'username_cua_A';"
```

Không truy vấn hoặc chia sẻ `password_hash`. Giá trị sau khi cập nhật phải khớp với giao diện.

## 6. Kiểm thử tự động liên quan

`mvn clean verify` kiểm tra toàn bộ module. Các test tập trung cho U2:

- `ProfileActionHandlerTest`: payload, quyền User/Admin, đọc hồ sơ, email trùng và mã lỗi.
- `UserProfileHandlerIntegrationTest`: cập nhật rồi đọc lại trực tiếp từ PostgreSQL; kiểm tra email trùng không ghi thay đổi.
- `ProfileSettingsPanelTest`: tải hồ sơ qua request, gửi DTO cập nhật, xử lý lỗi email trùng và giữ trạng thái local đúng.

`UserProfileHandlerIntegrationTest` cần PostgreSQL thật; nếu test bị skip thì cần chạy lại sau khi DB đã sẵn sàng. Test tự động không thay thế các bước chạy ứng dụng và kiểm thử giao diện ở mục 2-4.

# Hướng dẫn kiểm thử U3 - Khởi tạo lại mật khẩu

Hướng dẫn này bổ sung kiểm thử U3 trên cùng ứng dụng và PostgreSQL đã chuẩn bị ở phần U2. Luồng dùng `REQUEST_PASSWORD_RESET` với `PasswordRecoveryRequest` chỉ có email; không dùng action deprecated `RESET_PASSWORD`.

## 1. Cấu hình SMTP cục bộ

1. Tạo `server.properties` tại thư mục gốc repository nếu chưa có. File này đã bị Git ignore; không thêm, commit hoặc gửi đi cùng mật khẩu SMTP.
2. Thêm các thuộc tính dưới đây với thông tin từ nhà cung cấp SMTP của bạn:

   ```properties
   spring.mail.host=smtp.example.com
   spring.mail.port=587
   spring.mail.username=your-smtp-sender@example.com
   spring.mail.password=your-smtp-app-password
   spring.mail.properties.mail.smtp.auth=true
   spring.mail.properties.mail.smtp.starttls.enable=true
   spring.mail.properties.mail.smtp.starttls.required=true
   spring.mail.properties.mail.smtp.connectiontimeout=5000
   spring.mail.properties.mail.smtp.timeout=5000
   spring.mail.properties.mail.smtp.writetimeout=5000
   ```

   Thay các giá trị ví dụ bằng cấu hình SMTP thật. Nếu nhà cung cấp yêu cầu app password/token, dùng giá trị đó thay vì mật khẩu đăng nhập thông thường. `spring.mail.username` cũng được dùng làm địa chỉ gửi.
3. Chạy server từ thư mục gốc để ứng dụng nạp `server.properties`. Cấu hình trùng tên trong `.env` có thể được nạp sau và ghi đè; không khai báo các khóa `spring.mail.*` trùng lặp ở đó.
4. Không đưa mật khẩu hoặc token SMTP vào ảnh chụp, log chia sẻ, Git hay tài liệu nộp bài.

## 2. Chạy ứng dụng

Đảm bảo PostgreSQL đang chạy như phần U2, rồi mở hai terminal tại thư mục gốc:

**Terminal 1 - Server:**

```powershell
java -jar server\target\server.jar
```

Chờ server khởi động và giữ terminal mở. Nếu chỉnh SMTP trong lúc server đang chạy, khởi động lại server để nạp cấu hình mới.

**Terminal 2 - User Client:**

```powershell
java -jar user-client\target\user.jar
```

## 3. Kiểm thử bằng giao diện

### A. Email thuộc tài khoản đã đăng ký

1. Ở màn hình Sign In, bấm **Forgot password?**.
2. Nhập email của tài khoản thử nghiệm đã đăng ký và bấm **Request Temporary Password**.
3. Xác nhận giao diện hiện thông báo chung: **If the address is registered, a temporary password will be sent.**
4. Mở mailbox của địa chỉ đó, lấy mật khẩu mới trong email.
5. Quay lại Sign In, đăng nhập bằng username hoặc email và mật khẩu vừa nhận.

**Đạt:** nhận được email, mật khẩu mới đăng nhập được; mật khẩu cũ không còn dùng được.

### B. Email chưa đăng ký

1. Mở lại **Forgot password?** và nhập một email hợp lệ nhưng chưa có tài khoản.
2. Gửi yêu cầu.
3. Đối chiếu thông báo với trường hợp A.

**Đạt:** giao diện hiện cùng thông báo chung, không báo “email không tồn tại” và không gửi email.

### C. Email sai định dạng

Thử chuỗi như `not-an-email`.

**Đạt:** client yêu cầu nhập email hợp lệ và không gửi request đến server.

### D. SMTP lỗi và rollback

Chỉ thực hiện với tài khoản thử nghiệm mà bạn kiểm soát:

1. Ghi lại mật khẩu hiện tại của tài khoản.
2. Tạm đặt sai `spring.mail.host` trong `server.properties` để SMTP không kết nối được, rồi khởi động lại server.
3. Gửi yêu cầu khởi tạo lại mật khẩu cho email đã đăng ký.
4. Xác nhận client báo không thể xử lý yêu cầu; không có thông báo gửi thành công.
5. Khôi phục SMTP đúng và khởi động lại server.
6. Đăng nhập bằng mật khẩu cũ.

**Đạt:** lần gửi SMTP lỗi không đổi mật khẩu trong PostgreSQL; mật khẩu cũ vẫn đăng nhập được. Sau đó cấu hình SMTP đúng và chạy lại mục A để xác nhận luồng thành công.

## 4. Kiểm thử tự động

Từ thư mục gốc:

```powershell
mvn clean verify
```

Các test U3 chính:

- `PasswordRecoveryHandlerTest`: email không tồn tại vẫn trả `{}`; email hợp lệ sinh và băm mật khẩu; response không chứa mật khẩu; email sai định dạng bị từ chối; mail lỗi trả lỗi chung; action `RESET_PASSWORD` không được dùng.
- `PasswordRecoveryHandlerIntegrationTest`: cập nhật hash trong PostgreSQL, xác nhận mật khẩu trong email khớp hash, và xác nhận SMTP lỗi rollback thay đổi.
- `PasswordRecoveryDialogTest`: client gửi email qua request, hiển thị thông báo không tiết lộ email đã đăng ký, và không báo thành công khi server lỗi.

Hai kiểm thử PostgreSQL trong `PasswordRecoveryHandlerIntegrationTest` cần database thật; nếu bị `Skipped`, khởi động PostgreSQL như mục 1 của phần U2 rồi chạy lại. Không coi các test bị skip là đã xác minh thao tác DB/rollback.

# Hướng dẫn kiểm thử U4 - Cập nhật lại mật khẩu

U4 đổi mật khẩu của tài khoản đang đăng nhập bằng `CHANGE_PASSWORD` / `PasswordChangeRequest`. Yêu cầu chỉ gửi mật khẩu hiện tại và mật khẩu mới; xác nhận mật khẩu mới chỉ được kiểm tra ở giao diện. Không dùng `RESET_PASSWORD`.

## 1. Chuẩn bị và chạy ứng dụng

Đảm bảo PostgreSQL đã chạy theo phần U2. SMTP không cần cho U4. Từ thư mục gốc, kiểm tra build:

```powershell
mvn clean verify
```

Sau đó mở hai terminal:

**Terminal 1 - Server:**

```powershell
java -jar server\target\server.jar
```

**Terminal 2 - User Client:**

```powershell
java -jar user-client\target\user.jar
```

Đăng nhập bằng một tài khoản thử nghiệm có mật khẩu hiện tại mà bạn biết.

## 2. Đổi mật khẩu thành công

1. Mở **Profile** rồi bấm **Change Password**.
2. Nhập mật khẩu hiện tại đúng.
3. Nhập mật khẩu mới dài ít nhất 8 ký tự và nhập lại giống hệt vào ô xác nhận.
4. Bấm **Change Password**; chờ thông báo **Password changed successfully.**
5. Đăng xuất rồi đăng nhập bằng mật khẩu mới.
6. Đăng xuất lần nữa và thử mật khẩu cũ.

**Đạt:** đăng nhập bằng mật khẩu mới thành công; mật khẩu cũ bị từ chối với lỗi thông tin đăng nhập không hợp lệ.

## 3. Mật khẩu hiện tại sai

1. Đăng nhập lại bằng mật khẩu mới.
2. Mở **Profile** → **Change Password**.
3. Nhập sai mật khẩu hiện tại, nhập cùng một mật khẩu mới (ít nhất 8 ký tự) vào hai ô mật khẩu mới và xác nhận, rồi gửi.

**Đạt:** server trả `INVALID_CREDENTIALS` (giao diện báo **Current password is incorrect.**); không đổi mật khẩu. Đăng xuất rồi xác nhận mật khẩu mới trước đó vẫn đăng nhập được.

## 4. Kiểm tra xác thực phía client

- Để trống một trong các trường và gửi.
- Nhập mật khẩu mới dưới 8 ký tự.
- Nhập mật khẩu mới và ô xác nhận không khớp.

**Đạt:** client hiển thị lỗi phù hợp, không gửi yêu cầu đổi mật khẩu và mật khẩu hiện tại vẫn dùng được.

## 5. Kiểm thử tự động liên quan

- `ChangePasswordHandlerTest`: User/Admin được đổi mật khẩu của chính mình; mật khẩu hiện tại sai trả `INVALID_CREDENTIALS`; request chưa đăng nhập bị chặn; mật khẩu mới quá ngắn không ghi hash.
- `ChangePasswordHandlerIntegrationTest`: kiểm tra PostgreSQL lưu hash mới, BCrypt xác thực mật khẩu mới và từ chối mật khẩu cũ; lỗi hiện tại sai không làm thay đổi hash.
- `ChangePasswordDialogTest`: kiểm tra xác nhận/mật khẩu mới, gửi DTO và xử lý response thành công, sai mật khẩu hoặc lỗi kết nối.

`ChangePasswordHandlerIntegrationTest` cần PostgreSQL thật. Nếu test bị `Skipped`, khởi động DB theo phần U2 và chạy lại; chỉ build thành công không chứng minh đã kiểm tra ghi PostgreSQL.


# Hướng dẫn kiểm thử U6 - Danh sách bạn bè

Hướng dẫn này bổ sung quy trình chạy và kiểm thử thủ công chức năng **U6 - Danh sách bạn bè** trên `FriendsPanel`, bao gồm cả trường hợp đúng và trường hợp lỗi với dữ liệu PostgreSQL thật qua `SocketClient` (TCP).

Các action và sự kiện U6 sử dụng:
- `LIST_FRIENDS` (`FriendListRequest`) — tải và lọc danh sách bạn bè kèm trạng thái `ONLINE`/`OFFLINE`
- `SEARCH_USERS` (`UserSearchRequest`) — tìm người dùng theo tên hoặc username
- `SEND_FRIEND_REQUEST` (`FriendRequestTarget`) — gửi lời mời kết bạn và phát `FRIEND_REQUEST_CHANGED` tới người nhận
- `REMOVE_FRIEND` (`UserTarget`) — hủy kết bạn
- `BLOCK_USER` (`UserTarget`) — block người dùng, đồng thời hủy quan hệ bạn bè và các lời mời kết bạn đang chờ trong một `@Transactional`
- `PRESENCE_CHANGED` (`PresenceUpdate`) — cập nhật trạng thái `Online`/`Offline` theo thời gian thực khi bạn bè đăng nhập hoặc thoát

## 1. Chuẩn bị môi trường và dữ liệu kiểm thử

Đảm bảo Docker Desktop và PostgreSQL đã chạy sạch theo mục 1 của phần U2 (`docker compose up -d`).

1. Build và kiểm tra toàn bộ dự án:

   ```powershell
   mvn clean verify
   ```

   Kiểm tra log kết thúc với `BUILD SUCCESS`. Lưu ý: `FriendsHandlerIntegrationTest` cần kết nối PostgreSQL thật; nếu bị `Skipped` thì chưa xác minh thao tác DB/transaction thật, cần khởi động PostgreSQL rồi chạy lại.

2. Mở 3 terminal tại thư mục gốc repository để chạy 1 Server và 2 User Client (giả lập 2 tài khoản **A** và **B**):

   **Terminal 1 - Server:**

   ```powershell
   java -jar server\target\server.jar
   ```

   **Terminal 2 - User Client (Tài khoản A):**

   ```powershell
   java -jar user-client\target\user.jar
   ```

   **Terminal 3 - User Client (Tài khoản B):**

   ```powershell
   java -jar user-client\target\user.jar
   ```

3. Đăng ký hai tài khoản **A** và **B** nếu chưa có (theo bước tạo dữ liệu ở phần U2).
4. Lưu ý hiện tại **U7 (Phản hồi lời mời kết bạn)** chưa nằm trong phạm vi U6; để kiểm thử đầy đủ phần danh sách bạn bè / hủy kết bạn / block giữa A và B, bạn có thể chèn sẵn 1 dòng quan hệ bạn bè vào PostgreSQL (sau khi đã tạo A và B và biết `user_id` của A, B), hoặc dùng cặp tài khoản seed đã là bạn bè nếu có:

   ```powershell
   docker compose exec postgres psql -U chat_app -d chat_system -c "SELECT user_id, username, full_name, account_status FROM users ORDER BY user_id;"
   ```

   Ví dụ nếu `user_id` của A là `7` và B là `8` (`user_low_id < user_high_id`):

   ```powershell
   docker compose exec postgres psql -U chat_app -d chat_system -c "INSERT INTO friendships (user_low_id, user_high_id) VALUES (7, 8) ON CONFLICT DO NOTHING;"
   ```

   (Thay `7` và `8` bằng `user_id` thực tế của A và B; giữ `user_low_id < user_high_id`.)

## 2. Kiểm thử bằng giao diện

### A. Hiển thị danh sách bạn bè, lọc theo tên và trạng thái Online/Offline (`LIST_FRIENDS`)

1. Đăng nhập tài khoản **A** ở Terminal 2 (lúc này **B** ở Terminal 3 chưa đăng nhập).
2. Mở mục **Friends** ở thanh điều hướng bên trái (tab **My Friends**).
3. Kiểm tra danh sách tải từ server hiển thị tên đầy đủ và `@username` của **B** với trạng thái **Offline**.
4. Nhập một phần tên đầy đủ hoặc username của **B** vào ô lọc **Search by name or username**. Kiểm tra danh sách chỉ giữ lại bạn bè khớp tên; xóa ô lọc để hiển thị lại đầy đủ (có thể bấm **Refresh** để đối chiếu trực tiếp từ server).
5. Tích chọn **Show online only**.

**Đạt:** khi B chưa đăng nhập, trạng thái là `Offline`, không hiện nút **Create Group**, và biến mất khi bật **Show online only**. Tài khoản đã bị xóa (`deleted`) không xuất hiện trong danh sách.

### B. Tự cập nhật trạng thái Online/Offline theo thời gian thực (`PRESENCE_CHANGED`)

1. Trên cửa sổ của **A**, giữ màn hình **Friends** (thử cả trường hợp bỏ tích và trường hợp đang tích **Show online only**).
2. Ở Terminal 3, đăng nhập tài khoản **B**.
3. Quan sát ngay cửa sổ của **A** (không cần bấm Refresh): trạng thái của **B** tự chuyển từ **Offline** sang **Online** (màu xanh) và xuất hiện nút **Create Group** (nếu đang bật **Show online only**, **B** tự hiện ra trong danh sách).
4. Trên cửa sổ của **B**, bấm **Sign Out** (hoặc đóng cửa sổ ứng dụng).
5. Quan sát ngay cửa sổ của **A**: trạng thái của **B** tự chuyển lại thành **Offline** và nút **Create Group** biến mất (hoặc ẩn khỏi danh sách nếu đang bật **Show online only**).

**Đạt:** trạng thái Online/Offline của bạn bè tự cập nhật tức thì khi bạn bè đăng nhập hoặc thoát.

### C. Tìm theo tên và gửi lời mời kết bạn (`SEARCH_USERS` + `SEND_FRIEND_REQUEST`)

1. Chuẩn bị một tài khoản thứ ba **C** (chưa kết bạn và chưa block với **A**). Đăng nhập **C** ở Terminal 3 (hoặc đăng xuất **B** rồi đăng nhập **C**) để kiểm tra cả sự kiện đẩy tới người nhận.
2. Trên cửa sổ của **A**, trong **Friends**, chuyển sang tab **Find & Add Friends**.
3. **Trường hợp lỗi nhập rỗng:** để trống ô tìm kiếm và bấm **Search**.
   - **Đạt:** client báo `Enter a username or full name to search.` và không gửi request lên server.
4. **Trường hợp gửi thành công:** nhập một phần tên hoặc username của **C** rồi bấm **Search** -> bấm **Add Friend** trên dòng của **C**.
   - **Đạt:** client báo `Friend request sent to @<username_C>.`, nút đổi thành **Request Sent** (vô hiệu hóa); trên cửa sổ của **C**, thanh trạng thái phía dưới hiển thị thông báo có lời mời kết bạn mới (`New friend request from @<username_A>`) qua sự kiện `FRIEND_REQUEST_CHANGED`.
5. **Trường hợp lỗi gửi trùng (`ALREADY_EXISTS`):** tìm người đã là bạn bè hoặc người đang có lời mời `pending` giữa hai bên và thử gửi lại lời mời (nếu nút **Add Friend** còn bấm được từ kết quả cũ trước đó hoặc từ phía bên kia gửi ngược lại).
   - **Đạt:** server trả lỗi `ALREADY_EXISTS`, client hiển thị thông báo lỗi và không tạo bản ghi `pending` thứ hai.

### D. Hủy kết bạn (`REMOVE_FRIEND`)

1. Trên cửa sổ của **A**, chuyển về tab **My Friends** (đảm bảo **A** và **B** đang là bạn bè).
2. Bấm **Remove Friend** trên dòng của **B**, ở hộp thoại xác nhận chọn **No** (Hủy).
   - **Đạt:** **B** vẫn còn trong danh sách bạn bè.
3. Bấm **Remove Friend** lần nữa và chọn **Yes**.
   - **Đạt:** client báo `Removed @<username_B> from your friends list.`, **B** biến mất khỏi danh sách. Bấm **Refresh** hoặc đăng xuất/đăng nhập lại để xác nhận quan hệ bạn bè đã bị xóa khỏi PostgreSQL.

### E. Block tài khoản, hủy kết bạn, hủy lời mời đang chờ và chặn gửi lại (`BLOCK_USER`)

1. Đảm bảo **A** và **B** đang là bạn bè (hoặc có lời mời `pending` giữa hai bên).
2. Đăng nhập **B** ở Terminal 3, mở **Friends** → tab **Find & Add Friends**, tìm kiếm username/tên của **A** để dòng kết quả của **A** có nút **Add Friend** đang hiển thị sẵn trên màn hình của **B**.
3. Trên cửa sổ của **A** (tab **My Friends**), bấm **Block** trên dòng của **B**:
   - Thử chọn **No** trước: danh sách không đổi.
   - Bấm **Block** lại và chọn **Yes**.
   - **Đạt:** client báo `Blocked @<username_B>.`, **B** biến mất khỏi danh sách bạn bè của **A**.
4. Trên cửa sổ của **B**:
   - Bấm nút **Add Friend** trên dòng kết quả của **A** vừa tìm ở bước 2.
   - **Đạt:** server trả lỗi `BLOCKED_RELATIONSHIP` (`Cannot send friend request due to a blocked relationship`), client hiển thị thông báo lỗi màu đỏ và không gửi được lời mời.
   - Bấm **Search** tìm lại **A**: **A** không còn xuất hiện trong kết quả tìm kiếm (chặn hai chiều).
   - Mở tab **My Friends** và bấm **Refresh**: **A** không còn trong danh sách bạn bè của **B**.

## 3. Kiểm tra PostgreSQL (không bắt buộc)

Chạy các truy vấn chỉ đọc sau để đối chiếu dữ liệu thật trong DB:

```powershell
docker compose exec postgres psql -U chat_app -d chat_system -c "SELECT friendship_id, user_low_id, user_high_id, created_at FROM friendships ORDER BY friendship_id DESC LIMIT 10;"
docker compose exec postgres psql -U chat_app -d chat_system -c "SELECT friend_request_id, sender_user_id, receiver_user_id, status, created_at, responded_at FROM friend_requests ORDER BY friend_request_id DESC LIMIT 10;"
docker compose exec postgres psql -U chat_app -d chat_system -c "SELECT user_block_id, blocker_user_id, blocked_user_id, created_at FROM user_blocks ORDER BY user_block_id DESC LIMIT 10;"
```

Xác nhận:
- Khi gửi lời mời: `friend_requests` có dòng `status = 'pending'`, `responded_at IS NULL`.
- Khi hủy kết bạn: dòng tương ứng biến mất khỏi `friendships`.
- Khi block: `user_blocks` có dòng `(A, B)`, `friendships` giữa A và B bị xóa, mọi lời mời `pending` giữa A và B trong `friend_requests` chuyển sang `status = 'canceled'` với `responded_at` khác null.

## 4. Kiểm thử tự động liên quan

- `FriendsActionHandlerTest`: kiểm tra phân quyền (`UNAUTHENTICATED`, `UNAUTHORIZED` với Admin), `LIST_FRIENDS` (lọc tên + `Online`/`Offline`), `SEARCH_USERS` (loại bỏ block 2 chiều + `VALIDATION_FAILED` khi query rỗng), `SEND_FRIEND_REQUEST` (lưu pending + phát `FRIEND_REQUEST_CHANGED`, chặn `BLOCKED_RELATIONSHIP` cả 2 chiều, `ALREADY_EXISTS` khi đã là bạn/đang chờ), `REMOVE_FRIEND` (`{}` / `NOT_FOUND`), `BLOCK_USER` (block + xóa bạn + hủy pending + chặn block trùng `ALREADY_EXISTS`).
- `FriendsHandlerIntegrationTest`: kiểm tra trên PostgreSQL thật gồm `@Transactional` proxy trên `BlockUserHandler`, `LIST_FRIENDS` ẩn tài khoản đã xóa và lấy presence thật, `REMOVE_FRIEND` xóa khỏi DB, `BLOCK_USER` xóa `friendships` + hủy `friend_requests` pending + ghi `user_blocks`, và người bị block gửi lại lời mời bị trả `BLOCKED_RELATIONSHIP`.
- `FriendsPanelTest`: kiểm tra tải `LIST_FRIENDS` qua `SocketClient`, lọc tên/username, lọc `Show online only`, cập nhật `updatePresence` tức thì, tìm và gửi lời mời kết bạn + hiển thị lỗi `BLOCKED_RELATIONSHIP`, xác nhận/hủy `Remove Friend` và `Block`.
- `UserMainFrameTest`: kiểm tra đăng ký view `FriendsPanel` và điều hướng workspace.

# PhoneStore

Website bán điện thoại và phụ kiện theo kiến trúc client-server, giao tiếp REST/JSON.

## Công nghệ

- Backend: Java 17, Spring Boot 3.5, Spring Web, Spring Data JPA, Spring Security, JWT (jjwt), Validation, Maven.
- Cơ sở dữ liệu: MySQL 8.
- Frontend: JavaScript, React, Vite, React Router, Axios, Recharts; giỏ hàng dùng React Context và `localStorage`.
- Công cụ: Git/GitHub, Postman, MySQL Workbench.

## Khởi chạy

### Nâng cấp database hiện có

SQL khởi tạo và cập nhật database được gửi trong cuộc trò chuyện để bạn copy vào MySQL Workbench. Sao lưu database `phonestore` trước khi chạy; khách mua online vẫn phải đăng nhập, còn `customer_id` có thể NULL cho khách lẻ mua tại quầy.

### Backend

1. Cài JDK 17 và MySQL 8; Maven Wrapper sẽ tự tải Maven khi chạy lần đầu. Ứng dụng tạo database `phonestore` nếu tài khoản MySQL có quyền.
2. Tại thư mục `backend`, sao chép `.env.example` thành `.env`, cập nhật thông tin MySQL và đặt `JWT_SECRET` thành khóa Base64 ngẫu nhiên tối thiểu 32 byte. Có thể tạo khóa trong PowerShell:

   ```powershell
   $bytes = New-Object byte[] 32
   [System.Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
   [Convert]::ToBase64String($bytes)
   ```

   Dán kết quả vào `JWT_SECRET` trong `.env`; không đưa khóa vào Git hoặc chia sẻ công khai.
3. Trong thư mục `backend`, chạy `.\mvnw.cmd spring-boot:run`.
4. Kiểm tra API: `GET http://localhost:8080/api/health`.
5. Đăng ký: `POST /api/auth/register`; đăng nhập: `POST /api/auth/login`. Cả hai trả về access token JWT.
6. Để bật khôi phục mật khẩu, cấu hình `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` và `MAIL_FROM` trong `backend/.env`; với Gmail, dùng App Password thay cho mật khẩu đăng nhập thông thường. Liên kết reset hết hạn sau 15 phút.

### Tạo tài khoản quản trị đầu tiên

1. Đăng ký một tài khoản PhoneStore bình thường và ghi nhớ đúng email đó.
2. Trong MySQL Workbench, chọn database `phonestore` và chạy câu lệnh sau, thay email mẫu bằng email vừa đăng ký:

   ```sql
   UPDATE users
   SET role = 'ADMIN'
   WHERE email = 'admin@example.com'
     AND role = 'CUSTOMER';
   ```

3. Xác nhận Workbench báo một hàng được cập nhật, sau đó đăng xuất rồi đăng nhập lại để nhận JWT có quyền ADMIN.

Không tạo API nâng quyền công khai. Chỉ người có quyền truy cập cơ sở dữ liệu mới được cấp vai trò quản trị.

### Chức năng quản trị

- Mở `/admin` khi đăng nhập bằng tài khoản ADMIN.
- Quản lý thương hiệu, danh mục, điện thoại, phụ kiện và biến thể; mục đã dùng trong đơn chỉ được ngừng kích hoạt thay vì xóa vật lý.
- Admin chọn loại sản phẩm Điện thoại hoặc Phụ kiện; phụ kiện dùng loại biến thể “Thông số / kiểu” cho công suất, chuẩn kết nối hoặc thiết bị tương thích. Tạo danh mục như Sạc & cáp hoặc Tai nghe trước khi thêm sản phẩm.
- Cột `products.product_type` được Hibernate thêm khi backend khởi động; sản phẩm cũ mặc định là `PHONE`.
- Khi thêm hoặc sửa sản phẩm, Admin có thể tải ảnh JPEG/PNG tối đa 5 MB; ảnh được lưu trong thư mục backend `uploads/images`, không lưu dữ liệu ảnh trong MySQL. Khi sửa sản phẩm, để trống trường ảnh nếu muốn giữ ảnh hiện tại.
- Tồn kho sửa trực tiếp trong Quản trị chỉ dành cho điều chỉnh sau kiểm kê; nhập hàng thường ngày cần tạo và xác nhận phiếu nhập tại `/staff`.
- Duyệt đơn theo luồng `PENDING → CONFIRMED → SHIPPED → DELIVERED`; Admin chỉ có thể hủy trước khi bàn giao cho đơn vị vận chuyển. Hủy đơn sẽ hoàn tồn kho.
- Bán tại quầy ghi nhận trạng thái `COMPLETED`, nhân viên lập đơn và phương thức tiền mặt/chuyển khoản; khách có tài khoản được liên kết vào lịch sử giao dịch, khách lẻ không cần tài khoản.
- Biểu đồ doanh thu theo tháng/năm chỉ tính đơn online đã giao và đơn bán tại quầy đã hoàn tất, theo thời điểm hoàn tất; đơn chờ xử lý, đang giao hoặc đã hủy không được tính.
- Các API quản trị nằm dưới `/api/admin/**` và yêu cầu JWT có vai trò ADMIN.
- Admin có thể tạo tài khoản EMPLOYEE, xem tài khoản nhân viên/khách hàng và khóa/mở khóa tài khoản.
- Khách hàng, nhân viên và admin có thể cập nhật họ tên/số điện thoại tại `/profile`; khách hàng có thể lưu địa chỉ giao hàng mặc định để điền sẵn khi thanh toán. Email đăng nhập không thể sửa.
- Khách hàng có thể yêu cầu email đặt lại mật khẩu tại `/forgot-password`; chỉ token một lần còn hiệu lực 15 phút mới đổi được mật khẩu.
- Admin quản lý mã giảm giá tại tab `Khuyến mãi`: mã áp dụng cho toàn đơn, giảm theo phần trăm/số tiền, có ngày hiệu lực, đơn tối thiểu và giới hạn lượt sử dụng.
- Khách hàng xem ưu đãi tại `/promotions`; mã đã lưu được ghi trong `localStorage` theo tài khoản trên thiết bị hiện tại, không đồng bộ giữa các thiết bị. `GET /api/promotions/available` trả về mã đang hiệu lực; `POST /api/promotions/validate` kiểm tra mã theo giỏ hàng.
- Quy trình thanh toán COD có bước nhập/xác nhận thông tin nhận hàng, mã ưu đãi và ghi chú giao hàng; backend tự tính giảm giá theo giá trong database, lưu ghi chú/mã/mức giảm cùng đơn và hoàn lượt dùng nếu đơn bị hủy. Tích hợp cổng VNPAY chưa có.
- Checkout tải lại giá và tồn kho hiện tại trước khi khách xác nhận; nếu tổng tiền thay đổi, khách phải xem lại và xác nhận lại. Backend so sánh tổng khách đã xem với tổng tính tại thời điểm tạo đơn để tránh đặt hàng theo giá chưa được xác nhận.
- Đơn online hiện miễn phí giao hàng; tổng thanh toán gồm tiền hàng trừ ưu đãi, không cộng phí vận chuyển.
- Lịch sử đơn hàng hiển thị sản phẩm, địa chỉ, phương thức thanh toán, ghi chú giao hàng và từng lần đổi trạng thái. Khách có thể hủy đơn online của chính mình khi còn `PENDING` hoặc `CONFIRMED` qua `POST /api/orders/{orderId}/cancel`; thao tác hủy hoàn tồn kho và lượt sử dụng ưu đãi. Lịch sử trạng thái chỉ được ghi từ khi chức năng này được triển khai; các lần đổi trạng thái trước đó không thể khôi phục.
- Giỏ hàng được lưu riêng theo tài khoản trên trình duyệt; giỏ khách chưa đăng nhập được gộp vào tài khoản khi đăng nhập. Nếu cần đăng nhập lúc thanh toán, khách được đưa trở lại bước checkout sau khi đăng nhập.
- API bán hàng tại quầy: `POST /api/staff/sales`, quyền EMPLOYEE/ADMIN; body gồm `recipientName`, `phone`, `paymentMethod` (`CASH` hoặc `BANK_TRANSFER`), `items` và `customerId` tùy chọn.
- Nhân viên dùng `/staff` để bán hàng tại quầy và nhập kho; `/orders` và API lịch sử đơn chỉ dành cho khách hàng, tránh hiển thị lịch sử mua hàng cá nhân như danh sách đơn nghiệp vụ.
- Nhập hàng và bán lẻ tại quầy cần chạy SQL cập nhật đã được gửi qua MySQL Workbench trước khi sử dụng trên database hiện có. Đơn bán tại quầy không giao hàng; tồn kho giảm ngay khi tạo hóa đơn.

### Frontend

```powershell
cd frontend
npm install
npm run dev
```

Vite proxy các yêu cầu `/api` tới backend tại `http://localhost:8080`.


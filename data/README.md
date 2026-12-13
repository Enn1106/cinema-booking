# Thư mục dữ liệu dùng chung của nhóm

| Thành phần | Ý nghĩa |
|---|---|
| `movies.json` | Danh sách phim (tên, thể loại, thời lượng, độ tuổi, mô tả, tên tệp poster...) |
| `posters/` | Ảnh poster của từng phim (JPG, PNG hoặc WEBP, nên tỉ lệ 2:3, tối đa 5 MB) |

Hai thứ này được commit lên Git. Khi `movie-service` khởi động, phim nào trong `movies.json` chưa có trong database sẽ được thêm vào cùng poster.

## Cách thêm phim kèm poster

**Cách 1 - dùng trang Quản trị (dễ nhất):**
1. Đăng nhập `admin@demo.vn`, vào Quản trị, tab Phim, điền thông tin và bấm "Chọn ảnh từ máy" để tải poster.
   Ảnh được lưu thẳng vào `data/posters/`.
2. Bấm **Xuất movies.json**, lưu file vừa tải về đè lên `data/movies.json`.
3. `git add data/` rồi commit và push.
4. Bạn khác pull về, khởi động lại `movie-service` là thấy phim mới. Muốn cập nhật cả phim đã có: Quản trị, tab Phim, **Nhập movies.json**.

**Cách 2 - sửa tay:** chép ảnh vào `data/posters/`, thêm một mục vào `movies.json` với `"poster": "ten-file.jpg"`, rồi commit.

Trường `poster` có thể là tên tệp trong `posters/` hoặc một link `https://...`.
Trường `formats` (tùy chọn) là các định dạng chiếu, chỉ dùng khi sinh suất chiếu mẫu.

## Bản quyền

Chỉ dùng ảnh poster chính thức dùng cho mục đích giới thiệu phim hoặc ảnh nhóm tự thiết kế. Ảnh poster thuộc quyền của nhà phát hành;
bài làm này là sản phẩm học tập, không công khai lên mạng cùng ảnh poster khi chưa được phép.


// Thông tin thương hiệu và liên hệ của phòng khám

export const CLINIC = {
  address: "128 Nguyễn Văn Cừ, phường An Hoà, Thành phố Cần Thơ",
  phone: "0292 3838 686",
  hours: "Thứ Hai đến Chủ Nhật, 7:30 – 20:00",
} as const;

// Các lý do nên chọn phòng khám
export const REASONS: Array<{ title: string; body: string }> = [
  {
    title: "Bác sĩ có chứng chỉ hành nghề",
    body: "Mỗi bác sĩ trong phòng khám đều khai báo chứng chỉ và chuyên môn trong hệ thống. Bạn xem được ai đang phụ trách ca của bé.",
  },
  {
    title: "Bệnh án lưu lại, không mất",
    body: "Mỗi lần khám là một bệnh án có chẩn đoán, cách điều trị và đơn thuốc. Lần sau bác sĩ mở ra là thấy hết, không phải hỏi lại từ đầu.",
  },
  {
    title: "Thuốc và đồ dùng có nguồn gốc",
    body: "Kho của phòng khám ghi vết từng lần nhập và xuất. Hết hàng thì báo hết, không bán vống lên rồi hẹn.",
  },
];

// Các cam kết chăm sóc của phòng khám
export const COMMITMENTS: Array<{ title: string; body: string }> = [
  {
    title: "Báo giá trước khi làm",
    body: "Chi phí nói rõ trước khi bắt đầu. Phát sinh giữa chừng thì gọi hỏi bạn, không tự quyết rồi tính tiền sau.",
  },
  {
    title: "Không kê thuốc thừa",
    body: "Đơn thuốc chỉ có thứ bé cần. Bạn xem được từng loại, liều dùng và số ngày ngay trong hồ sơ của mình.",
  },
  {
    title: "Trả lời khi bạn lo",
    body: "Sau khi khám, bé có gì bất thường thì gọi cho phòng khám. Không phải chờ đến lịch tái khám mới hỏi được.",
  },
];

// Các bước đặt lịch khám
export const BOOKING_STEPS: Array<{ title: string; body: string }> = [
  {
    title: "Thêm hồ sơ thú cưng",
    body: "Tên, loài, giống và ngày sinh. Bác sĩ cần biết khám cho bé nào trước khi bạn chọn giờ.",
  },
  {
    title: "Chọn ngày",
    body: "Lịch mở theo ngày. Ngày nào kín chỗ sẽ hiện rõ để bạn khỏi mất công thử.",
  },
  {
    title: "Chọn giờ còn trống",
    body: "Chỉ những khung giờ thật sự còn chỗ mới hiện ra. Hệ thống tự xếp bác sĩ đang rảnh cho ca của bạn.",
  },
  {
    title: "Ghi lý do rồi gửi",
    body: "Bé có biểu hiện gì thì ghi vào. Bác sĩ đọc trước nên khi bạn đến là vào việc luôn.",
  },
];

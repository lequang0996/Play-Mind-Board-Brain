# WebRTC dùng JNI nên phải giữ nguyên tên lớp/phương thức
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**
# Giữ thông tin dòng lệnh để đọc stack trace đã deobfuscate (mapping.txt)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# Bản phát hành: bỏ mọi lệnh ghi Logcat (không lộ thông tin nội bộ cho người dò app)
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
    public static int w(...);
    public static int e(...);
}
# Dồn các lớp đã đổi tên vào một gói, khó đọc cấu trúc app hơn khi dịch ngược
-repackageclasses ''
-allowaccessmodification

# R8 "strict full mode" (mặc định từ AGP 9): -keep không kèm thành viên thì KHÔNG còn giữ hàm dựng mặc định.
# WorkManager (kéo theo bởi AdMob) tạo WorkDatabase_Impl, Worker, InputMerger bằng phản chiếu -> phải giữ hàm dựng,
# thiếu là app chết ngay lúc mở ("Failed to create an instance of androidx.work.impl.WorkDatabase").
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class * extends androidx.work.ListenableWorker { public <init>(android.content.Context, androidx.work.WorkerParameters); }
-keep class * extends androidx.work.InputMerger { public <init>(); }

# WebView mesaj dinleyicileri androidx.webkit üzerinden çağrılır; ek kural gerekmez.

# WorkManager (eşitleme arka plan turu) Room veritabanını yansımayla, argümansız kurucusundan açar.
# AGP 9'un R8'i bu kurucuyu siliyordu; uygulama açılışta çöküyordu (0.1.13).
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }

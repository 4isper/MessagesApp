# Project-specific ProGuard rules.

# WorkManager's Room database (pulled in by Glance) is created reflectively by
# Room via Class.forName("androidx.work.impl.WorkDatabase_Impl").newInstance().
# The room-runtime 2.2.5 consumer rule keeps only the class name without its
# members, so R8 full mode strips the constructor and fields and the app
# crashes in InitializationProvider before the first screen. Keep the whole
# generated database implementation with its constructor and members.
-keep class * extends androidx.room.RoomDatabase {
    <init>();
    *;
}

# 디버그 빌드에는 사용되지 않지만, 릴리스 빌드에 대비한 기본 규칙입니다.
# youtubedl-android(Jackson 사용) 관련 클래스 보호
-keep class com.yausername.youtubedl_android.mapper.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn com.fasterxml.jackson.**

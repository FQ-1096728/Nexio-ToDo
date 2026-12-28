# 保留 Gson 反射使用的数据模型字段（发布构建开启混淆时生效）
-keep class com.youxu.todo.data.** { *; }
-keepattributes Signature
-keepattributes *Annotation*

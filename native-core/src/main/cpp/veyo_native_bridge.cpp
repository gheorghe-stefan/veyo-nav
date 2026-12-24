#include <jni.h>
#include <string>

namespace {
constexpr const char* kNativeCoreHealth = "veyo-native-core 0.1.0 (C++17) OK";
}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_veyo_nav_nativecore_NativeCoreBridge_nativeHealthCheck(
    JNIEnv* env,
    jobject /* thiz */) {
    return env->NewStringUTF(kNativeCoreHealth);
}

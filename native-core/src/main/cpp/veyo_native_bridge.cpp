#include <algorithm>
#include <cmath>
#include <jni.h>
#include <string>

namespace {
constexpr const char* kNativeCoreHealth = "veyo-native-core 0.2.0 (C++17 + DR) OK";
constexpr double kMaxSpeedMps = 55.0;
constexpr double kConfidenceTauSec = 45.0;
}  // namespace

extern "C" JNIEXPORT jstring JNICALL
Java_com_veyo_nav_nativecore_NativeCoreBridge_nativeHealthCheck(
    JNIEnv* env,
    jobject /* thiz */) {
    return env->NewStringUTF(kNativeCoreHealth);
}

extern "C" JNIEXPORT jdoubleArray JNICALL
Java_com_veyo_nav_nativecore_NativeCoreBridge_nativeAdvanceDeadReckoning(
    JNIEnv* env,
    jobject /* thiz */,
    jdouble currentDistanceMeters,
    jdouble speedMps,
    jdouble accelMps2,
    jdouble deltaSeconds,
    jdouble elapsedOutageSeconds,
    jdouble totalRouteLengthMeters) {
    const double dt = std::max(0.0, static_cast<double>(deltaSeconds));
    const double nextSpeed = std::clamp(
        static_cast<double>(speedMps) + static_cast<double>(accelMps2) * dt,
        0.0,
        kMaxSpeedMps);
    const double avgSpeed = 0.5 * (static_cast<double>(speedMps) + nextSpeed);
    const double nextDistance = std::clamp(
        static_cast<double>(currentDistanceMeters) + avgSpeed * dt,
        0.0,
        std::max(0.0, static_cast<double>(totalRouteLengthMeters)));
    const double outage = std::max(0.0, static_cast<double>(elapsedOutageSeconds));
    const double confidence = std::clamp(std::exp(-outage / kConfidenceTauSec), 0.0, 1.0);

    jdouble values[3] = {nextDistance, nextSpeed, confidence};
    jdoubleArray result = env->NewDoubleArray(3);
    if (result != nullptr) {
        env->SetDoubleArrayRegion(result, 0, 3, values);
    }
    return result;
}

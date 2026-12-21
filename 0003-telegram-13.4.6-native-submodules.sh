#!/usr/bin/env bash
# Cookiegram: native layer -> Telegram 13.4.6 (7421)
# Apply AFTER 0001 and 0002. Run from the repository root.
# Upstream (TelegramMessenger/Telegram-Android 4a0740d) replaced vendored webrtc/breakpad/
# usrsctplib/libsrtp sources with submodules and pinned all native submodules to new commits.
set -euo pipefail
cd "$(git rev-parse --show-toplevel)"

echo "[1/3] removing vendored sources that are now submodules / dropped upstream"
for d in TMessagesProj/jni/voip/webrtc TMessagesProj/jni/third_party/breakpad \
         TMessagesProj/jni/third_party/usrsctplib TMessagesProj/jni/third_party/libsrtp \
         TMessagesProj/jni/third_party/wamr TMessagesProj/lib/jlatexmath; do
  git rm -r -q -f --ignore-unmatch "$d"
  rm -rf "$d"
done
while read -r f; do
  [ -n "$f" ] && git rm -q -f --ignore-unmatch -- "$f"
done <<'LIST'
TMessagesProj/jni/Application.mk
TMessagesProj/jni/prebuild/build_prisma.sh
TMessagesProj/jni/prebuild/build_tlottie.sh
TMessagesProj/jni/prebuild/build_wamr.sh
TMessagesProj/jni/prebuild/lib/arm64-v8a/libiwasm.a
TMessagesProj/jni/prebuild/lib/arm64-v8a/libprisma.a
TMessagesProj/jni/prebuild/lib/arm64-v8a/libtlottie.a
TMessagesProj/jni/prebuild/lib/arm64-v8a/libwallet_engine.a
TMessagesProj/jni/prebuild/lib/armeabi-v7a/libiwasm.a
TMessagesProj/jni/prebuild/lib/armeabi-v7a/libprisma.a
TMessagesProj/jni/prebuild/lib/armeabi-v7a/libtlottie.a
TMessagesProj/jni/prebuild/lib/armeabi-v7a/libwallet_engine.a
TMessagesProj/jni/prebuild/lib/x86/libiwasm.a
TMessagesProj/jni/prebuild/lib/x86/libprisma.a
TMessagesProj/jni/prebuild/lib/x86/libtlottie.a
TMessagesProj/jni/prebuild/lib/x86/libwallet_engine.a
TMessagesProj/jni/prebuild/lib/x86_64/libiwasm.a
TMessagesProj/jni/prebuild/lib/x86_64/libprisma.a
TMessagesProj/jni/prebuild/lib/x86_64/libtlottie.a
TMessagesProj/jni/prebuild/lib/x86_64/libwallet_engine.a
TMessagesProj/jni/sqlite/sqlite3.c
TMessagesProj/jni/sqlite/sqlite3.h
TMessagesProj/jni/voip/ReferenceCoreEmbedded.cpp
TMessagesProj/jni/voip/third_party/jni_zero/core.cc
TMessagesProj/jni/voip/third_party/jni_zero/core.h
TMessagesProj/jni/voip/third_party/jni_zero/generate_jni/JniInit_jni.h
TMessagesProj/jni/voip/third_party/jni_zero/generate_jni/JniUtil_jni.h
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/AccessedByNative.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/CalledByNative.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/CalledByNativeForTesting.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/CalledByNativeUnchecked.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/CheckDiscard.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/JNINamespace.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/JniStaticTestMocker.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/NativeClassQualifiedName.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/NativeLibraryLoadedStatus.java
TMessagesProj/jni/voip/third_party/jni_zero/java/src/org/jni_zero/NativeMethods.java
TMessagesProj/jni/voip/third_party/jni_zero/jni_int_wrapper.h
TMessagesProj/jni/voip/third_party/jni_zero/jni_zero_helper.h
TMessagesProj/jni/voip/third_party/jni_zero/scoped_java_ref.cc
TMessagesProj/jni/voip/third_party/jni_zero/scoped_java_ref.h
LIST

echo "[2/3] pinning submodules to the commits used by upstream 13.4.6"
git update-index --add --cacheinfo 160000,0ba93d87ea300178ad8d2c0f6acdf636163d0000,TMessagesProj/jni/mtproto-engine
git update-index --add --cacheinfo 160000,acbf59f0b6108af3afff0d64c7125ac25a27884a,TMessagesProj/jni/tgcalls
git update-index --add --cacheinfo 160000,d9b93ccc244c39cb02fc9a3413dbeeed0ac95e70,TMessagesProj/jni/third_party/absl
git update-index --add --cacheinfo 160000,3dc4b63808921e914a3fb1fa61869abc3938781b,TMessagesProj/jni/third_party/boringssl
git update-index --add --cacheinfo 160000,6c7bee685677fd997a431302be4fea8ea4017606,TMessagesProj/jni/third_party/dav1d
git update-index --add --cacheinfo 160000,74e4393595cf2b5857f0da925c4e0dd74ea306e5,TMessagesProj/jni/third_party/ffmpeg
git update-index --add --cacheinfo 160000,94640c63c20eacdf70e37e23198d9ab53c802ebd,TMessagesProj/jni/third_party/libprisma
git update-index --add --cacheinfo 160000,cd5d177bf1fde755ddb4c7f0d9ff7693f8b49e5e,TMessagesProj/jni/third_party/libsrtp
git update-index --add --cacheinfo 160000,6df3ec34557879fff673706f4a1d9fbd0f3a6f0e,TMessagesProj/jni/third_party/libvpx
git update-index --add --cacheinfo 160000,1e2e3a35993609da1d89ac170b907719d555f4b3,TMessagesProj/jni/third_party/libyuv
git update-index --add --cacheinfo 160000,1bca62311e447fd9c39fc93de2c4b96cd5ce971c,TMessagesProj/jni/third_party/openh264
git update-index --add --cacheinfo 160000,6a37f061f4eda0c6594c91ecf99b5ff498c8c124,TMessagesProj/jni/third_party/sframe
git update-index --add --cacheinfo 160000,57520227c95396ce39ba6ecaac8d475b78dd3964,TMessagesProj/jni/third_party/sqlite
git update-index --add --cacheinfo 160000,70dc7786290e6481693242ab9f296b6e446576e1,TMessagesProj/jni/tinyasr
git update-index --add --cacheinfo 160000,5fea3f090665ecec763589a5b1c5af43595e3e6d,TMessagesProj/jni/tinylid
git update-index --add --cacheinfo 160000,59164037c284f877c75b9b791d2cdd098b4352a9,TMessagesProj/jni/tlottie
git update-index --add --cacheinfo 160000,a0d05eaabffd719627c9e7304604d60af04acb32,TMessagesProj/jni/twidget/nova-safe
git update-index --add --cacheinfo 160000,fc24c4ebaf8cbdf4ffb4efa9b5ef2fbe504c11f4,TMessagesProj/jni/twidget/twidget
git update-index --add --cacheinfo 160000,e4601ae1873e5421d46eb4020124241531460adf,TMessagesProj/jni/twidget/widget-sandbox
git update-index --add --cacheinfo 160000,f52456fd658c01de0551d23a44ebfffe0f35c128,TMessagesProj/jni/voip/webrtc
git update-index --add --cacheinfo 160000,7f5bf74af829081093b01155dbdd85acd2ee7c90,TMessagesProj_Modules/jlatexmath
git update-index --add --cacheinfo 160000,393837e1b6f2591d0fa943c176fefeb5952955ad,TMessagesProj_Modules/media

echo "[3/3] fetching submodules (large, needs network)"
git submodule sync --recursive
git submodule update --init --recursive --depth 1 || \
  echo "NOTE: some submodule could not be fetched shallowly, re-run without --depth"
echo "done"

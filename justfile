alias bf := build_fujisud
alias bm := build_manager

build_fujisud:
    cross build --target aarch64-linux-android --release --manifest-path ./userspace/fujisud/Cargo.toml

build_manager: build_fujisud
    cp userspace/fujisud/target/aarch64-linux-android/release/fujisud manager/app/src/main/jniLibs/arm64-v8a/libfujisud.so
    cd manager && ./gradlew aDebug

clippy:
    cargo fmt --manifest-path ./userspace/fujisud/Cargo.toml
    cross clippy --target x86_64-pc-windows-gnu --release --manifest-path ./userspace/fujisud/Cargo.toml
    cross clippy --target aarch64-linux-android --release --manifest-path ./userspace/fujisud/Cargo.toml

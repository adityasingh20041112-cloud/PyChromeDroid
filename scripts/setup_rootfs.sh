#!/usr/bin/env bash
# PyChromeDroid Rootfs Builder
# Run this on Linux/WSL2 to generate the Alpine ARM64 rootfs with Chromium, Xvfb, x11vnc, and Python
# Output: app/src/main/assets/rootfs-arm64.tar.gz

set -euo pipefail

ROOTFS_DIR="./alpine-arm64"
OUT_TAR="../app/src/main/assets/rootfs-arm64.tar.gz"
ALPINE_URL="https://dl-cdn.alpinelinux.org/alpine/v3.19/releases/aarch64/alpine-minirootfs-3.19.1-aarch64.tar.gz"

echo "=== PyChromeDroid Rootfs Builder ==="
echo "Target: $OUT_TAR"
echo "Alpine: $ALPINE_URL"
echo ""

# Clean up previous build
rm -rf "$ROOTFS_DIR"
mkdir -p "$ROOTFS_DIR"

# Download and extract Alpine base
echo "[1/6] Downloading Alpine ARM64 minirootfs..."
curl -L "$ALPINE_URL" | tar -xz -C "$ROOTFS_DIR"

# Configure DNS
echo "nameserver 8.8.8.8" > "$ROOTFS_DIR/etc/resolv.conf"
echo "nameserver 1.1.1.1" >> "$ROOTFS_DIR/etc/resolv.conf"

# Copy qemu for cross-architecture chroot if needed
ARCH=$(uname -m)
if [ "$ARCH" != "aarch64" ]; then
    echo "[2/6] Setting up QEMU user-mode emulation for cross-compile..."
    if [ -f /usr/bin/qemu-aarch64-static ]; then
        cp /usr/bin/qemu-aarch64-static "$ROOTFS_DIR/usr/bin/"
    else
        echo "WARNING: qemu-aarch64-static not found. Install qemu-user-static for cross-build."
        echo "  Ubuntu/Debian: apt install qemu-user-static"
        echo "  Arch: pacman -S qemu-user-static"
        echo "  Fedora: dnf install qemu-user-static"
    fi
else
    echo "[2/6] Native ARM64 build - no QEMU needed"
fi

# Install packages inside chroot
echo "[3/6] Installing packages in chroot (this takes several minutes)..."
chroot "$ROOTFS_DIR" /bin/sh -c "
    apk update && \
    apk add --no-cache \
        chromium \
        xvfb \
        x11vnc \
        python3 \
        py3-pip \
        py3-websockets \
        py3-requests \
        py3-pillow \
        ttf-dejavu \
        ttf-freefont \
        fontconfig \
        nss \
        freetype \
        harfbuzz \
        mesa-dri-gallium \
        mesa-gallium \
        libdrm \
        libx11 \
        libxcb \
        libxext \
        libxfixes \
        libxrender \
        libxi \
        libxtst \
        udev \
        dbus \
        && \
    echo 'Packages installed successfully'
"

# Install Python packages
echo "[4/6] Installing Python packages..."
chroot "$ROOTFS_DIR" /bin/sh -c "
    pip3 install --no-cache-dir --break-system-packages \
        playwright==1.40.0 \
        websockets==12.0 \
        requests==2.31.0 \
        pillow==10.0.0 \
        && \
    echo 'Python packages installed successfully'
"

# Create required directories
echo "[5/6] Creating application directories..."
chroot "$ROOTFS_DIR" /bin/sh -c "
    mkdir -p /root/extensions /root/scripts /root/profile /root/sdk
    chmod 755 /root/extensions /root/scripts /root/profile /root/sdk
"

# Clean up QEMU binary before packaging
if [ "$ARCH" != "aarch64" ]; then
    rm -f "$ROOTFS_DIR/usr/bin/qemu-aarch64-static"
fi

# Package rootfs
echo "[6/6] Packaging rootfs tarball..."
mkdir -p "$(dirname "$OUT_TAR")"
tar -czf "$OUT_TAR" -C "$ROOTFS_DIR" .

# Verify
SIZE=$(du -h "$OUT_TAR" | cut -f1)
echo ""
echo "=== Build Complete ==="
echo "Rootfs created: $OUT_TAR ($SIZE)"
echo ""
echo "Next steps:"
echo "1. Copy libproot.so to app/src/main/jniLibs/arm64-v8a/"
echo "2. Open project in Android Studio and build"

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

# Note: On modern Ubuntu/Debian with qemu-user-binfmt, binfmt_misc handles aarch64 chroot automatically.
ARCH=$(uname -m)
if [ "$ARCH" != "aarch64" ] && [ -f /usr/bin/qemu-aarch64-static ]; then
    echo "[2/6] Copying qemu-aarch64-static..."
    cp /usr/bin/qemu-aarch64-static "$ROOTFS_DIR/usr/bin/"
else
    echo "[2/6] Architecture: $ARCH (using native or binfmt_misc)"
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
        py3-greenlet \
        ttf-dejavu \
        ttf-freefont \
        fontconfig \
        nss \
        freetype \
        harfbuzz \
        mesa-dri-gallium \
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

# Install Python packages (websockets, requests, pillow, greenlet already installed via apk)
echo "[4/6] Installing Playwright..."
chroot "$ROOTFS_DIR" /bin/sh -c "
    pip3 install --no-cache-dir --break-system-packages playwright && \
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
rm -rf "$ROOTFS_DIR"

# Verify
SIZE=$(du -h "$OUT_TAR" | cut -f1)
echo ""
echo "=== Build Complete ==="
echo "Rootfs created: $OUT_TAR ($SIZE)"
echo ""
echo "Next steps:"
echo "1. Copy libproot.so to app/src/main/jniLibs/arm64-v8a/"
echo "2. Open project in Android Studio and build"

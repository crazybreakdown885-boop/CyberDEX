# cyberDEX — Android gaming launcher

Native Android launcher and tools for ARM64 devices, with an on-demand Debian ARM64 userspace.

## Implemented modules
- Launcher tabs for games, installed Android apps, screen sharing, Linux, controllers, storage and settings.
- Wi-Fi receiver discovery using local UDP broadcast; receiver advertises a six-digit pairing PIN and listening port.
- H.264 MediaProjection sender service, AES-GCM authenticated stream packets, heartbeat and immersive receiver surface.
- Stream profiles for low-latency, balanced and high-quality capture.
- Debian Bookworm ARM64 rootfs and PRoot installer, launched on demand.
- Visual Debian package catalog for Chromium, XFCE/VNC components, developer tools and utilities.
- code-server (VS Code in a browser) install/run actions and an in-app WebView shortcut.
- Discord Web shortcut inside CyberDEX.
- Draggable CPU/RAM overlay, with Android overlay permission.
- Controller input device listing, axis diagnostics, vibration test and a saved dead-zone profile.
- Android document-tree access for internal storage, SD card and USB storage; authenticated HTTPS WebDAV browsing and downloads.

## Linux setup
Install Debian from the Linux tab, open the app catalog, update apt, then install XFCE/VNC or code-server. The code-server page opens inside CyberDEX at `http://127.0.0.1:8080`. The XFCE setup installs the desktop packages and VNC server; the VNC server is restricted to localhost. A VNC viewer is still required to display that desktop; there is not yet an embedded VNC viewer or complete graphical Linux desktop shell inside the launcher.

## Screen sharing
Open the receiver on the display device. On the sending device, open Stream and select the discovered receiver. Android asks for MediaProjection permission. Discovery and the stream protocol are implemented in separate native modules. Local network broadcast must be permitted by the Wi-Fi network; guest networks and AP/client isolation can block discovery. USB networking works only when Android exposes a network interface such as RNDIS.

## Controller and performance limitations
The overlay reports Android CPU and RAM usage; it cannot reliably read the true FPS of arbitrary games without privileged/system access. The dead-zone slider applies to CyberDEX diagnostics only; it cannot rewrite raw input for every third-party game. LED control and universal remapping require controller-specific protocols and are not included.

## Not yet integrated
- SMB/CIFS network shares (WebDAV is supported).
- Embedded VNC viewer / fully integrated desktop Linux display.
- Native ARM64 Discord desktop client (Discord Web shortcut is provided).
- Universal controller LED control and game-wide dead-zone injection.
- Reliable FPS capture for arbitrary Android games.
- USB temporary-file/ring-buffer transport independent of a network interface.

## Build and release
GitHub Actions runs protocol self-tests, builds the debug APK, and publishes an APK asset when a version tag beginning with `v` is pushed. CI compilation is not a substitute for physical device testing.

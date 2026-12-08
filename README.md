# cyberDEX 1.0.0 — Java rebuild

A clean Java-native Android rebuild focused on low-latency screen mirroring.

## Architecture
- Android runtime: Java, MediaProjection, MediaCodec H.264, SurfaceView.
- Security: six-digit pairing PIN, PBKDF2-HMAC-SHA256 key derivation, HMAC proof, AES-256-GCM authenticated packets.
- Local transport: TCP with TCP_NODELAY and a small framing protocol. Works over local Wi-Fi and over USB only when Android exposes a network interface such as RNDIS.
- Receiver: dedicated immersive video surface, aspect-ratio-preserving fit, live decoded FPS and measured round-trip time.
- Sender: foreground media-projection service, partial CPU wake lock while streaming, encoder worker and heartbeat worker.

## Python tooling
The Android application itself is Java. Python is used only for protocol tooling and automated checks; Python is not used to bypass Android's MediaProjection or foreground-service APIs.

## Pairing
1. Open Receiver on the display device.
2. Copy an IP address shown by its network interfaces and note the six-digit PIN.
3. On the sender, choose a profile, start screen capture, and enter the receiver IP/PIN.
4. For USB, enable USB tethering/RNDIS on the device that exposes the network and use the IP shown for that interface.

## Important transport limits
USB is not a universal direct Android-to-Android data channel. This implementation uses a USB network interface (RNDIS) when the ROM, cable, host/device roles, and tethering support it. It does not yet implement the originally discussed shared encrypted temporary-file/ring-buffer USB transport.
TCP is reliable but can accumulate latency under packet loss. A future UDP/RTP transport with frame dropping and jitter control is needed for the lowest possible latency.

## Background limits
The sender runs as a foreground media-projection service and holds a partial wake lock during the active session. Android, vendor battery management, force-stop, reboot, or revoked screen-capture permission can still stop it. No app can guarantee survival after a force-stop or device shutdown.

## Compatibility
Minimum Android API 21. Hardware H.264 availability and performance depend on each device. Android 5 receiver compatibility still requires physical testing on the target device.

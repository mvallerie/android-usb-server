# TICKET-026: [HW] Return the device to Android when the PC detaches

- **Status:** in_progress
- **Milestone:** 7
- **Priority:** P2
- **Dependencies:** 009, 012

## Problem
The app holds the device from Start to Stop. A controller used both on the Shield and, during
streaming sessions, on the PC needs a manual Stop and Start around every session.

## Intended outcome
An option (off by default) that leaves the device with Android until a PC attaches and gives it back
when the PC detaches, without changing the USB/IP protocol or the client.

## Scope
- Claim on import, release and driver re-probe on detach, in the Rust core.
- Lost connections keep the device for a configurable delay (default 60 s, 0 = keep).
- Settings, status text and notification show who has the device.

## Exclusions
- Automatic re-attach on the PC (the Linux `usbip` tool has none).

## Acceptance criteria
1. Option off: behaviour unchanged.
2. Option on, sharing started, no PC: Android still sees the controller.
3. `usbip attach`: Android loses the controller, the PC gets it.
4. `usbip detach`: Android gets it back; a second attach/detach cycle works.
5. PC network cable unplugged for 5 s: the session resumes. For 30 s: the device stays claimed, then
   returns to Android after the delay.
6. Device unplugged and replugged during a session: the server listens again, a new attach works.
7. A full Moonlight/Sunshine session with attach and detach as prep commands.

## Validation plan
Host: `cargo test --locked`. Hardware (Shield at `$S`, Steam Controller puck `28de:1304`):

| # | Action | Check |
|---|---|---|
| all | keep open | `adb logcat -s UsbIpCore UsbIpBridge EventHub` |
| 1 | option off, start sharing, attach, detach | `adb shell dumpsys input \| grep -i -A1 valve` stays empty until Stop |
| 2 | option on, stop and start sharing | `adb shell getevent -lp` lists the puck; notification says "Device is with Android" |
| 3 | `usbip attach -r $S -b 1-1` | `EventHub: Removed device`; on the PC `lsusb -d 28de:1304` |
| 4 | `usbip detach -p <port>`, twice | `client … detached`, `kernel driver bound again`, `device returned to Android`, `EventHub: … device` added |
| 4b | same, with `tshark -i <if> -f 'host '$S' and tcp port 3240' -Y 'tcp.flags.fin==1 \|\| tcp.flags.reset==1'` | first packet from the PC is a FIN |
| 5 | unplug the PC's cable 5 s, then 30 s | 5 s: input resumes. 30 s: `connection … lost`, then `device returned to Android` after the delay |
| 6 | replug the device while attached | port gone from `usbip port`; attach works again |
| 7 | start and quit a session in Moonlight | as 3 and 4 |

## Required evidence
- Test output; logcat for each hardware step.

## Implementation notes / affected files
- `backend.rs` (`acquire` / `release`), `usbfs.rs`, `usbfs_sys.rs`, `engine.rs`, `server.rs`,
  `descriptors.rs`, `jni_bridge.rs`; `BridgeService.kt`, `SettingsActivity.kt`, `UsbDevices.kt`,
  `NativeBridge.kt`. Design: "Return on detach" in `docs/architecture.md`.

## Remaining uncertainties / blockers
- Nothing has run on a Shield yet: criteria 1–7 are open.
- Whether the puck's interfaces 0 and 1 use a multi-interface driver on the Shield is unknown.

## Progress / evidence so far (2026-12-07)
- 74 host tests pass, 10 of them new. The socket-level detach/reset test passed 300 runs in a row.
- Simulated detach under gamepad-like traffic (4 requests outstanding, 0.3 ms delay each way, report
  every 4 / 1 / 0.25 ms): recognised 4000 times out of 4000.
- Cut detection measured with the server's socket options: 12.3 s idle, 10.5 s with data in flight.

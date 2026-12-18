# Default frame for this fork

Unless the owner specifies another device, "the frame" means the Dragon Touch
Classic15 Pro running Frame Calendar and iPhoto Frame Saver. This selects a
target, not permission to change it. Follow the [private record and backup
rules](docs/frame-records.md) before making changes.

Read `frames/classic15-pro/SETUP.md` or, on Windows, the shared record at
`$env:LOCALAPPDATA\FrameRecords\classic15-pro\SETUP.md`. The LAN endpoint is
private Git configuration shared by worktrees, not a tracked file. On a new
clone, confirm the address with the owner and set `git config --local
frame.target "HOST:5555"`. Never guess a target or expose ADB to the internet.

Use Android SDK Platform-Tools on the trusted LAN. In PowerShell:

```powershell
$target = git config --local --get frame.target
if (!$target) { throw 'Confirm the frame address before connecting.' }
$adb = "$env:LOCALAPPDATA\FrameTools\platform-tools\adb.exe"
if (!(Test-Path $adb)) { $adb = (Get-Command adb -ErrorAction Stop).Source }
& $adb connect $target
& $adb -s $target shell getprop ro.product.model
& $adb -s $target shell dumpsys power | Select-String 'mWakefulness=|mStayOn=|Display Power'
& $adb -s $target shell dumpsys dreams | Select-String 'mCurrentDreamName'
```

Expect `Classic15 pro`. Stop if offline or the identity doesn't match. ADB
can be offline while the calendar still responds. Keep using `-s $target`.

For a blank screen, capture power, dream and backlight state before rebooting.
Full Android sleep (`Asleep`, display `OFF`) ignores touch on this model;
the screensaver's overnight backlight-off mode keeps touch active. Don't
disable scheduled darkness to fix daytime sleep.

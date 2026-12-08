![Icon](res/icon32.png)

# sym2fa

HOTP/TOTP 2FA authenticator for J2ME phones, forked from [Hotpants](https://github.com/baumschubser/hotpants) with bulk `.txt` import.

## Features

- Generates 6- and 8-digit TOTP/HOTP codes.
- QR scanner and bulk import from `.txt` (`otpauth://` lines).
- Companion web exporter ([Sym2FA-Web](https://github.com/resymbian/Sym2FA-Web)) for Google Authenticator QR exports.

## Install

1. Download `sym2fa-<version>.jar` from [Releases](../../releases).
2. Copy it to your phone and open it from the File Manager.
3. Grant camera/file permissions when prompted.

## Build

```sh
./tools/bootstrap.sh
./tools/build.sh
```

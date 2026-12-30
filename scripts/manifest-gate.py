"""Read aapt dump permissions from stdin."""
import re
import sys
shared = {"FOREGROUND_SERVICE_MEDIA_PLAYBACK","USE_BIOMETRIC","USE_FINGERPRINT","READ_EXTERNAL_STORAGE","READ_MEDIA_IMAGES","READ_MEDIA_VIDEO","READ_MEDIA_AUDIO",
          "READ_MEDIA_VISUAL_USER_SELECTED","FOREGROUND_SERVICE","FOREGROUND_SERVICE_DATA_SYNC"}
def check(flavor, permissions):
    allowed = shared | {"core":set(),"play":{"INTERNET"},"full":{"INTERNET","MANAGE_EXTERNAL_STORAGE"},
                        **{name:{"MANAGE_EXTERNAL_STORAGE"} for name in ("standard","foss","system")}}[flavor]
    if permissions != allowed:
        raise ValueError(f"{flavor}: unexpected permission difference {permissions ^ allowed}")

if sys.argv[1]=="test":
    for name,fixture in [("play",shared|{"INTERNET","MANAGE_EXTERNAL_STORAGE"}),("core",shared|{"INTERNET"}),("core",shared|{"MANAGE_EXTERNAL_STORAGE"}),
                         ("full",shared),("full",shared|{"INTERNET","MANAGE_EXTERNAL_STORAGE","CAMERA"})]:
        try:
            check(name,fixture)
        except ValueError:
            continue
        raise AssertionError(name)
else:
    check(sys.argv[1],set(re.findall(r"uses-permission[^\n]*?android\.permission\.([A-Z_]+)",sys.stdin.read())))

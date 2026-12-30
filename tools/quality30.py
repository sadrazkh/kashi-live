"""Generate a local, synthetic two-height HLS test pattern for the opt-in Android probe."""
from pathlib import Path
import subprocess

ROOT = Path(__file__).resolve().parents[1] / "app/build/probe-assets/quality"


def generate():
    ROOT.mkdir(parents=True, exist_ok=True)
    master = ["#EXTM3U", "#EXT-X-VERSION:3"]
    for w,h,rate in [(426,240,320000),(854,480,1100000)]:
        # A moving test pattern and silence avoid relying on a remote live service.
        subprocess.run([
            "ffmpeg","-v","error","-y","-f","lavfi","-i",f"testsrc2=size={w}x{h}:rate=24",
            "-f","lavfi","-i","anullsrc=r=48000:cl=stereo","-t","46",
            "-c:v","libx264","-threads","2","-preset","ultrafast","-b:v",str(rate),
            "-g","24","-sc_threshold","0","-c:a","aac","-b:a","48k","-f","hls",
            "-hls_time","1","-hls_list_size","0","-hls_playlist_type","vod",
            "-hls_segment_filename",f"{h}-%02d.ts",f"{h}.m3u8"
        ],cwd=ROOT, check=True,timeout=120)
        master.extend([f"#EXT-X-STREAM-INF:BANDWIDTH={rate+96000},RESOLUTION={w}x{h}",f"{h}.m3u8"])
    (ROOT/"master.m3u8").write_text("\n".join(master)+"\n",encoding="ascii")


if __name__=="__main__":
    generate()

"""Deterministic original synthesized music/effects for the DP port.
No upstream melody sampled or reused. Generated assets accompany GPL-3.0 port.
"""
import math
import random
import struct
import wave

RATE = 16000
TAU = 2 * math.pi

def write(path, samples):
    with wave.open(str(path), "wb") as w:
        w.setnchannels(1)
        w.setsampwidth(2)
        w.setframerate(RATE)
        w.writeframes(b"".join(struct.pack("<h", int(max(-1, min(1, x)) * 32767)) for x in samples))

def hz(note):
    return 440 * 2 ** ((note - 69) / 12)

def generate_audio(assets):
    # 8 bars at 120 BPM. Original minor-key electronic sequence.
    bass = [45, 45, 48, 43, 41, 41, 43, 40]
    lead = [
        [69, 72, 76, 72, 67, 69, 72, 76],
        [69, 72, 79, 76, 72, 67, 64, 67],
        [72, 76, 79, 76, 74, 72, 67, 64],
        [67, 70, 74, 70, 65, 67, 70, 74],
        [65, 69, 72, 69, 64, 65, 69, 72],
        [65, 69, 76, 72, 69, 65, 64, 65],
        [67, 71, 74, 71, 65, 67, 71, 74],
        [64, 68, 71, 74, 71, 68, 64, 67],
    ]
    rng = random.Random(1903)
    def music():
        for i in range(RATE * 16):
            t = i / RATE
            bar = int(t / 2)
            step = int(t * 4) % 8
            u = t % .25
            beat = t % .5
            f = hz(lead[bar][step])
            root = hz(bass[bar] + (12 if step in (3, 7) else 0))
            env = min(1, u / .008) * max(0, 1 - u / .25)
            pulse = .12 * (math.sin(TAU*f*u) + .25*math.sin(TAU*f*3*u)) * env
            low = .23 * math.sin(TAU*root*u) * env
            kick = .28 * math.sin(TAU*(52*beat + 2.2*(1-math.exp(-beat*36)))) * math.exp(-beat*22)
            hat = .035 * (rng.random()*2-1) * math.exp(-u*65)
            edge = min(1, t/.02, (16-t)/.02)
            yield (pulse+low+kick+hat)*edge
    write(assets / "dp_music.wav", music())
    for name, duration in (("fire", .15), ("pickup", .24), ("hit", .20), ("lift", .32)):
        def effect():
            for i in range(int(duration*RATE)):
                t = i/RATE
                x=t/duration
                env=min(1,t/.004)*(1-x)**2
                if name=="fire":
                    sample=.6*(rng.random()*2-1)+.3*math.sin(TAU*(170*t-240*t*t))
                elif name=="pickup":
                    sample=math.sin(TAU*(550*t+1100*t*t))*.65
                elif name=="hit":
                    sample=.5*math.sin(TAU*(150*t-210*t*t))+.3*(rng.random()*2-1)
                else:
                    sample=.45*math.sin(TAU*(120*t+160*t*t))+.2*math.sin(TAU*240*t)
                yield sample*env
        write(assets / ("dp_"+name+".wav"), effect())

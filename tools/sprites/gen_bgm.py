import wave
import math
import struct
import os

output_path = os.path.join("src", "main", "resources", "media", "audio", "valley_theme.wav")
os.makedirs(os.path.dirname(output_path), exist_ok=True)

sample_rate = 22050
duration_sec = 4.0
num_samples = int(sample_rate * duration_sec)

# Simple arpeggio melody (C major pentatonic: C4, E4, G4, A4)
notes = [261.63, 329.63, 392.00, 440.00, 523.25, 440.00, 392.00, 329.63]
note_duration = int(sample_rate * 0.5)

with wave.open(output_path, 'w') as wav_file:
    wav_file.setnchannels(1) # mono
    wav_file.setsampwidth(2) # 16-bit
    wav_file.setframerate(sample_rate)
    
    frames = bytearray()
    for i in range(num_samples):
        note_idx = (i // note_duration) % len(notes)
        freq = notes[note_idx]
        # square wave / sine wave blend for 8-bit RPG feel
        t = i / sample_rate
        val = math.sin(2 * math.pi * freq * t) * 0.3 + (1.0 if math.sin(2 * math.pi * freq * t) > 0 else -1.0) * 0.1
        # envelope
        env = 1.0 - ((i % note_duration) / note_duration) * 0.2
        sample = int(val * env * 32767)
        sample = max(-32768, min(32767, sample))
        frames.extend(struct.pack('<h', sample))
        
    wav_file.writeframes(bytes(frames))

print("Generated BGM:", output_path)

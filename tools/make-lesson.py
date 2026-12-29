import ctypes as c
from pathlib import Path
import subprocess
import tempfile
import wave

import espeakng_loader as espeak
from PIL import Image, ImageDraw, ImageFont

LESSONS = [
    ('ORDERING COFFEE', '#0e4f45', '#e6c999', [
        ('Barista', 'Hi! What can I get for you?'),
        ('Customer', 'Could I get a small latte, please?'),
        ('Barista', 'Sure. Would you like it hot or iced?'),
        ('Customer', 'Iced, please. Can I have oat milk?'),
        ('Barista', 'Of course. Is that for here or to go?'),
        ('Customer', 'To go, thanks. That is all for me.'),
    ]),
    ('ASKING FOR DIRECTIONS', '#25405e', '#e9be9e', [
        ('Visitor', 'Excuse me. How do I get to the station?'),
        ('Local', 'Go straight for two blocks.'),
        ('Local', 'Then turn left at the bookstore.'),
        ('Visitor', 'Is it far from here?'),
        ('Local', 'No, it is about a ten-minute walk.'),
        ('Visitor', 'Perfect. Thanks for your help!'),
    ]),
]
WIDTH, HEIGHT, SECONDS = 960, 540, 10
FONTS = Path('/System/Library/Fonts/Supplemental')


def card(path, index, text, label, title, dark, accent):
    image = Image.new('RGB', (WIDTH, HEIGHT), '#f7f0e5')
    draw = ImageDraw.Draw(image)
    draw.rounded_rectangle((30, 30, 930, 510), radius=35, fill=dark)
    draw.ellipse((759, 69, 858, 168), outline=accent, width=3)
    draw.ellipse((797, 119, 896, 218), outline=accent, width=3)
    bold = lambda size: ImageFont.truetype(str(FONTS / 'Arial Bold.ttf'), size)
    serif = ImageFont.truetype(str(FONTS / 'Georgia.ttf'), 39)
    draw.text((66, 63), 'L O O P   /   S P O K E N   E N G L I S H', font=bold(18), fill=accent)
    draw.text((66, 165), title, font=bold(32), fill='white')
    draw.text((68, 239), label.upper(), font=bold(19), fill=accent)
    draw.text((66, 291), text, font=serif, fill='white')
    draw.line((68, 400, 892, 400), fill=accent, width=1)
    draw.text((68, 428), f'{index + 1:02d} / 06', font=bold(22), fill=accent)
    draw.text((892, 428), 'LISTEN  /  REPEAT', font=bold(20), fill=accent, anchor='ra')
    image.save(path)


def main():
    library = espeak.load_library()
    root = Path(espeak.get_data_path()).parent
    sample_rate = library.espeak_Initialize(2, 0, str(root).encode(), 0)
    if sample_rate <= 0:
        raise RuntimeError('eSpeak NG could not initialize')
    chunks = []
    callback_type = c.CFUNCTYPE(c.c_int, c.POINTER(c.c_short), c.c_int, c.c_void_p)

    @callback_type
    def on_audio(samples, count, _):
        if samples and count:
            chunks.append(c.string_at(samples, count * 2))
        return 0

    library.espeak_SetSynthCallback(on_audio)
    library.espeak_SetParameter(1, 151, 0)
    library.espeak_Synth.argtypes = [c.c_char_p, c.c_size_t, c.c_uint, c.c_int, c.c_uint, c.c_uint, c.c_void_p, c.c_void_p]
    output = Path('app/src/main/res/raw/daily_english.mp4').resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory() as scratch:
        scratch = Path(scratch)
        clips = []
        for title, dark, accent, lines in LESSONS:
            for i, (speaker, text) in enumerate(lines):
                prefix = scratch / f'line-{len(clips)}'
                png, wav, mp4 = (prefix.with_suffix(suffix) for suffix in ('.png', '.wav', '.mp4'))
                card(png, i, text, speaker, title, dark, accent)
                chunks.clear()
                result = library.espeak_SetVoiceByName(b'en-us+f2' if speaker in ('Barista', 'Visitor') else b'en-us+m2')
                if result:
                    raise RuntimeError(f'Could not set voice: {result}')
                line = text.encode()
                result = library.espeak_Synth(line, len(line) + 1, 0, 1, 0, 1, None, None)
                spoken = b''.join(chunks)
                if result or not spoken:
                    raise RuntimeError(f'Could not synthesize speech: {result}')
                pad = b'\0' * (sample_rate * 2 // 2)
                audio = (pad + spoken).ljust(sample_rate * SECONDS * 2, b'\0')
                with wave.open(str(wav), 'wb') as sound:
                    sound.setparams((1, 2, sample_rate, 0, 'NONE', 'not compressed'))
                    sound.writeframes(audio)
                subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-loop', '1', '-framerate', '24', '-i', str(png),
                    '-i', str(wav), '-t', str(SECONDS), '-c:v', 'libx264', '-g', '24', '-pix_fmt', 'yuv420p',
                    '-c:a', 'aac', '-b:a', '48k', str(mp4)], check=True)
                clips.append(f"file '{mp4}'")
        listing = scratch / 'clips.txt'
        listing.write_text('\n'.join(clips))
        subprocess.run(['ffmpeg', '-loglevel', 'error', '-y', '-f', 'concat', '-safe', '0', '-i', str(listing),
            '-c', 'copy', '-movflags', '+faststart', str(output)], check=True)


if __name__ == '__main__':
    main()

import librosa
import numpy as np

def get_mel_spectrogram(filepath, number_mels, padding):
    try:
        # Load audio file
        loaded_audio, audio_sampling_rate = librosa.load(filepath)

        # Normalize audio data between -1 and 1
        normalized_audio = librosa.util.normalize(loaded_audio)

        # Generate mel scaled filterbanks
        mel = librosa.feature.melspectrogram(
            normalized_audio,
            sr=audio_sampling_rate,
            n_mels=number_mels
        )

        # Convert sound intensity to log amplitude:
        mel_db = librosa.amplitude_to_db(abs(mel))

        # Normalize between -1 and 1
        normalized_mel = librosa.util.normalize(mel_db)

        # Should we require padding
        shape = normalized_mel.shape[1]
        if padding > 0 & shape < padding:
            diff = padding - shape
            left = diff // 2
            right = diff - left
            normalized_mel = np.pad(
                normalized_mel,
                pad_width=((0, 0), (left, right)),
                mode='constant'
            )

    except Exception as e:
        print(f"Error in extract mel features: {e}")
        return None

    return normalized_mel
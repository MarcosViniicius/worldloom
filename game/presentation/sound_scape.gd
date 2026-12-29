class_name SoundScape
extends Node

const SAMPLE_RATE := 22050

var enabled := true
var _headless := false
var _player: AudioStreamPlayer = null
var _streams: Dictionary[String, AudioStreamWAV] = {}


func _ready() -> void:
	_headless = DisplayServer.get_name() == "headless" or AudioServer.get_driver_name() == "Dummy"
	if _headless:
		return
	_player = AudioStreamPlayer.new()
	_player.volume_db = -8.0
	add_child(_player)
	_streams["tap"] = _build_tone([330.0], 0.055, 0.25)
	_streams["coin"] = _build_tone([1318.5, 1975.5], 0.11, 0.30)
	_streams["power"] = _build_tone([440.0, 554.37, 659.25], 0.16, 0.26)
	_streams["festival"] = _build_tone([523.25, 659.25, 783.99, 1046.5], 0.26, 0.28)
	_streams["era"] = _build_tone([392.0, 523.25, 659.25, 783.99], 0.30, 0.30)
	_streams["build"] = _build_tone([261.6, 392.0, 523.25], 0.18, 0.26)


func set_enabled(active: bool) -> void:
	enabled = active


func play_tap() -> void:
	_play("tap")


func play_coin() -> void:
	_play("coin")


func play_power() -> void:
	_play("power")


func play_festival() -> void:
	_play("festival")


func play_era() -> void:
	_play("era")


func play_build() -> void:
	_play("build")


func _play(kind: String) -> void:
	if not enabled or _headless or _player == null or not _streams.has(kind):
		return
	_player.stream = _streams[kind]
	_player.play()


func _build_tone(freqs: Array[float], duration: float, gain: float) -> AudioStreamWAV:
	var count := maxi(1, int(SAMPLE_RATE * duration))
	var pcm := PackedByteArray()
	pcm.resize(count * 2)
	var step := duration / float(maxi(1, freqs.size()))
	for i in range(count):
		var t := float(i) / float(SAMPLE_RATE)
		var note_idx := mini(freqs.size() - 1, int(t / step))
		var freq: float = freqs[note_idx]
		var local_t := t - float(note_idx) * step
		var env := exp(-local_t * 14.0) * minf(1.0, t * 80.0)
		var sample := sin(TAU * freq * t) * gain * env
		var val := clampi(int(sample * 32767.0), -32767, 32767)
		pcm.encode_s16(i * 2, val)
	var stream := AudioStreamWAV.new()
	stream.format = AudioStreamWAV.FORMAT_16_BITS
	stream.mix_rate = SAMPLE_RATE
	stream.stereo = false
	stream.data = pcm
	return stream

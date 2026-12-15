extends RefCounted
class_name ShadowfallPixelArtFactory

const INK := Color("#100b19")
const DEEP := Color("#24162e")
const VIOLET := Color("#65416f")
const LAVENDER := Color("#c59ad1")
const BLOOD := Color("#a51f45")
const RED := Color("#ef4d69")
const GOLD := Color("#f0bd73")

static func _rect(img: Image, x: int, y: int, w: int, h: int, color: Color) -> void:
	for py in range(maxi(0, y), mini(img.get_height(), y + h)):
		for px in range(maxi(0, x), mini(img.get_width(), x + w)):
			img.set_pixel(px, py, color)

static func _circle(img: Image, cx: int, cy: int, radius: int, color: Color) -> void:
	for y in range(cy - radius, cy + radius + 1):
		for x in range(cx - radius, cx + radius + 1):
			if x >= 0 and y >= 0 and x < img.get_width() and y < img.get_height() and Vector2(x-cx, y-cy).length_squared() <= radius * radius:
				img.set_pixel(x, y, color)

static func hero_frames() -> SpriteFrames:
	var frames := SpriteFrames.new()
	frames.remove_animation("default")
	frames.add_animation("idle")
	frames.add_animation("run")
	frames.add_animation("jump")
	frames.add_animation("attack")
	frames.set_animation_speed("idle", 3.0)
	frames.set_animation_speed("run", 9.0)
	frames.set_animation_speed("jump", 5.0)
	frames.set_animation_speed("attack", 12.0)
	frames.set_animation_loop("idle", true)
	frames.set_animation_loop("run", true)
	frames.set_animation_loop("jump", false)
	frames.set_animation_loop("attack", false)
	for i in range(2):
		frames.add_frame("idle", _hero_texture(i, "idle"))
	for i in range(4):
		frames.add_frame("run", _hero_texture(i, "run"))
	frames.add_frame("jump", _hero_texture(0, "jump"))
	frames.add_frame("jump", _hero_texture(1, "jump"))
	frames.add_frame("attack", _hero_texture(0, "attack"))
	frames.add_frame("attack", _hero_texture(1, "attack"))
	return frames

static func _hero_texture(frame: int, pose: String) -> Texture2D:
	var img := Image.create(32, 40, false, Image.FORMAT_RGBA8)
	img.fill(Color(0,0,0,0))
	_rect(img, 9 + (frame % 2), 17, 15, 17, Color("#501c3a"))
	_rect(img, 8 + (frame % 2), 20, 17, 11, BLOOD)
	_rect(img, 7 + (frame % 2), 23, 18, 8, RED)
	_rect(img, 10, 11, 12, 12, DEEP)
	_rect(img, 9, 8, 14, 8, Color("#35233f"))
	_rect(img, 11, 5, 11, 9, Color("#6e4a77"))
	_rect(img, 12, 7, 9, 7, INK)
	_rect(img, 14, 10, 2, 2, Color("#f5d9c5"))
	_rect(img, 18, 10, 2, 2, Color("#f5d9c5"))
	_rect(img, 11, 17, 12, 3, GOLD)
	_rect(img, 13, 20, 3, 8, Color("#d2b9c9"))
	_rect(img, 8, 30, 7, 7, INK)
	_rect(img, 18, 30, 7, 7, INK)
	_rect(img, 7, 35, 9, 3, Color("#75617d"))
	_rect(img, 17, 35, 9, 3, Color("#75617d"))
	if pose == "run":
		if frame % 2 == 0:
			_rect(img, 5, 32, 9, 4, BLOOD)
			_rect(img, 19, 29, 8, 5, INK)
		else:
			_rect(img, 7, 29, 8, 5, INK)
			_rect(img, 18, 33, 10, 4, BLOOD)
	elif pose == "jump":
		_rect(img, 6, 25, 7, 4, RED)
		_rect(img, 19, 24, 8, 4, RED)
		_rect(img, 8, 31, 8, 4, INK)
		_rect(img, 18, 31, 8, 4, INK)
	elif pose == "attack":
		_rect(img, 21, 17, 9, 3, Color("#c7d9e8"))
		_rect(img, 27, 14, 2, 8, GOLD)
		_rect(img, 22, 16, 8, 1, Color("#f5f2e9"))
	if frame == 1 and pose == "idle":
		_rect(img, 7, 18, 3, 10, RED)
	return ImageTexture.create_from_image(img)

static func enemy_texture() -> Texture2D:
	var img := Image.create(32, 32, false, Image.FORMAT_RGBA8)
	img.fill(Color(0,0,0,0))
	_rect(img, 7, 12, 18, 16, Color("#242332"))
	_rect(img, 9, 8, 14, 13, Color("#55515f"))
	_rect(img, 10, 5, 12, 8, Color("#77717c"))
	_rect(img, 11, 13, 4, 3, RED)
	_rect(img, 18, 13, 4, 3, RED)
	_rect(img, 5, 25, 9, 5, INK)
	_rect(img, 18, 25, 9, 5, INK)
	_rect(img, 6, 10, 4, 5, Color("#b7a4b7"))
	_rect(img, 22, 10, 4, 5, Color("#b7a4b7"))
	return ImageTexture.create_from_image(img)

static func spike_texture() -> Texture2D:
	var img := Image.create(48, 20, false, Image.FORMAT_RGBA8)
	img.fill(Color(0,0,0,0))
	for i in range(3):
		var x := i * 16
		_rect(img, x + 1, 15, 14, 4, INK)
		for y in range(0, 16):
			for px in range(0, 16):
				if px >= 7 - y / 2 and px <= 9 + y / 2:
					img.set_pixel(x + px, y, Color("#c5b7c9") if y < 12 else Color("#6f6477"))
	return ImageTexture.create_from_image(img)

static func portal_texture() -> Texture2D:
	var img := Image.create(40, 64, false, Image.FORMAT_RGBA8)
	img.fill(Color(0,0,0,0))
	_rect(img, 8, 4, 24, 56, Color("#4b214e"))
	_rect(img, 5, 8, 30, 48, Color("#a33b70"))
	_rect(img, 9, 11, 22, 42, Color("#e66b9c"))
	_rect(img, 12, 14, 16, 36, Color("#20142f"))
	_rect(img, 15, 17, 10, 30, Color("#6e3b87"))
	_rect(img, 17, 21, 6, 22, Color("#d58ed1"))
	_rect(img, 2, 55, 36, 7, GOLD)
	return ImageTexture.create_from_image(img)

static func background_texture(seed_value: int = 17) -> Texture2D:
	var img := Image.create(640, 360, false, Image.FORMAT_RGBA8)
	for y in range(360):
		var t := float(y) / 360.0
		var c := Color("#111022").lerp(Color("#32182e"), t * 0.8)
		for x in range(640):
			img.set_pixel(x, y, c)
	var rng := RandomNumberGenerator.new()
	rng.seed = seed_value
	for i in range(90):
		var x := rng.randi_range(0, 639)
		var y := rng.randi_range(8, 220)
		img.set_pixel(x, y, Color("#bda6d0") if i % 4 == 0 else Color("#695a83"))
	_circle(img, 490, 88, 42, Color("#5b263e"))
	_circle(img, 490, 88, 35, Color("#d56a75"))
	_circle(img, 477, 78, 35, Color("#321c36"))
	for tower in range(8):
		var x := tower * 94 - 20 + rng.randi_range(-12, 12)
		var w := rng.randi_range(36, 66)
		var h := rng.randi_range(90, 190)
		var base := 300 - h
		_rect(img, x, base, w, h, Color("#171525"))
		_rect(img, x + 7, base + 14, 4, h - 20, Color("#282035"))
		_rect(img, x + w - 12, base + 25, 4, h - 30, Color("#241b32"))
		for wx in range(x + 10, x + w - 8, 15):
			_rect(img, wx, base + 22, 5, 10, Color("#9b4058"))
		for px in range(x - 5, x + w + 6):
			var roof_y := base - int((1.0 - absf(float(px - (x + w/2)) / float(w/2))) * 24.0)
			if px >= 0 and px < 640 and roof_y >= 0 and roof_y < 360:
				img.set_pixel(px, roof_y, Color("#171525"))
				if roof_y + 1 < 360: img.set_pixel(px, roof_y + 1, Color("#171525"))
	for y in range(285, 360):
		for x in range(640):
			if (x + y) % 17 < 2:
				img.set_pixel(x, y, Color("#39253b"))
	return ImageTexture.create_from_image(img)

static func platform_texture() -> Texture2D:
	var img := Image.create(128, 28, false, Image.FORMAT_RGBA8)
	img.fill(Color("#2a2034"))
	_rect(img, 0, 0, 128, 4, Color("#b28a9d"))
	_rect(img, 0, 4, 128, 3, Color("#66425d"))
	for x in range(0, 128, 16):
		_rect(img, x, 8, 15, 1, Color("#483249"))
		_rect(img, x + 7, 8, 1, 9, Color("#483249"))
		_rect(img, x + 2, 18, 12, 1, Color("#3d2c43"))
	_rect(img, 0, 25, 128, 3, INK)
	return ImageTexture.create_from_image(img)

extends CharacterBody2D
signal jumped
signal landed

# Responsive platform movement tuned for a fast, precise dark-fantasy platformer.
const SPEED := 225.0
const GROUND_ACCEL := 1850.0
const AIR_ACCEL := 1150.0
const FRICTION := 2200.0
const JUMP_VELOCITY := -405.0
const JUMP_CUT := 0.48
const COYOTE_TIME := 0.105
const JUMP_BUFFER_TIME := 0.13

var gravity: float = float(ProjectSettings.get_setting("physics/2d/default_gravity"))
var animation_time := 0.0
var coyote_timer := 0.0
var jump_buffer := 0.0
var landing_timer := 0.0
var facing := 1.0
var was_on_floor := false
var body_color := Color("#151321")
var armor_color := Color("#30243f")
var cloak_color := Color("#9f173f")
var cloak_shadow := Color("#4b1538")
var trim_color := Color("#d64b78")
var eye_color := Color("#ff477e")
var skin_style := 0

func set_skin(index: int) -> void:
	skin_style = clampi(index, 0, 7)
	match skin_style:
		0: # Default
			body_color = Color("#151321"); armor_color = Color("#30243f"); cloak_color = Color("#9f173f"); cloak_shadow = Color("#4b1538"); trim_color = Color("#d64b78"); eye_color = Color("#ff477e")
		1: # Shadow
			body_color = Color("#10101c"); armor_color = Color("#20243d"); cloak_color = Color("#343a78"); cloak_shadow = Color("#171b3d"); trim_color = Color("#8b8dff"); eye_color = Color("#a99aff")
		2: # Hooded
			body_color = Color("#171126"); armor_color = Color("#29203d"); cloak_color = Color("#5a238d"); cloak_shadow = Color("#281044"); trim_color = Color("#bd70ff"); eye_color = Color("#d7a0ff")
		3: # King
			body_color = Color("#211522"); armor_color = Color("#59351d"); cloak_color = Color("#a82e38"); cloak_shadow = Color("#501d2b"); trim_color = Color("#ffc45e"); eye_color = Color("#ffe28a")
		4: # Mask
			body_color = Color("#11101d"); armor_color = Color("#29233e"); cloak_color = Color("#4d267d"); cloak_shadow = Color("#251440"); trim_color = Color("#a65cff"); eye_color = Color("#df9cff")
		5: # Ghost
			body_color = Color("#10202c"); armor_color = Color("#24465a"); cloak_color = Color("#35a9cf"); cloak_shadow = Color("#15516e"); trim_color = Color("#83edff"); eye_color = Color("#b7f8ff")
		6: # Blood
			body_color = Color("#20131c"); armor_color = Color("#453044"); cloak_color = Color("#d5d5e8"); cloak_shadow = Color("#62647c"); trim_color = Color("#ff476c"); eye_color = Color("#ff5b72")
		7: # Demon
			body_color = Color("#1d0b12"); armor_color = Color("#4b1724"); cloak_color = Color("#c51e36"); cloak_shadow = Color("#5a1025"); trim_color = Color("#ff443f"); eye_color = Color("#ff2424")
	queue_redraw()

func _ready() -> void:
    collision_layer = 1
    collision_mask = 1
    var shape := CollisionShape2D.new()
    var capsule := CapsuleShape2D.new()
    capsule.radius = 8.0
    capsule.height = 38.0
    shape.shape = capsule
    shape.position = Vector2(0, -1)
    add_child(shape)
    was_on_floor = is_on_floor()
    queue_redraw()

func _physics_process(delta: float) -> void:
    animation_time += delta
    if is_on_floor():
        coyote_timer = COYOTE_TIME
    else:
        coyote_timer = maxf(0.0, coyote_timer - delta)

    if Input.is_action_just_pressed("ui_accept"):
        jump_buffer = JUMP_BUFFER_TIME
    else:
        jump_buffer = maxf(0.0, jump_buffer - delta)

    var direction := Input.get_axis("ui_left", "ui_right")
    if absf(direction) > 0.01:
        facing = signf(direction)
    var acceleration := GROUND_ACCEL if is_on_floor() else AIR_ACCEL
    if absf(direction) > 0.01:
        velocity.x = move_toward(velocity.x, direction * SPEED, acceleration * delta)
    else:
        velocity.x = move_toward(velocity.x, 0.0, FRICTION * delta * (1.0 if is_on_floor() else 0.32))

    if not is_on_floor():
        velocity.y += gravity * delta

    if jump_buffer > 0.0 and coyote_timer > 0.0:
        velocity.y = JUMP_VELOCITY
        jump_buffer = 0.0
        coyote_timer = 0.0
        jumped.emit()

    if Input.is_action_just_released("ui_accept") and velocity.y < 0.0:
        velocity.y *= JUMP_CUT

    move_and_slide()

    if is_on_floor() and not was_on_floor:
        landing_timer = 0.12
        landed.emit()
    landing_timer = maxf(0.0, landing_timer - delta)
    was_on_floor = is_on_floor()
    queue_redraw()

func _draw_limb(a: Vector2, b: Vector2, width: float, tint: Color) -> void:
    var axis := b - a
    var normal := Vector2(-axis.y, axis.x).normalized() * width * 0.5
    draw_colored_polygon(PackedVector2Array([a + normal, a - normal, b - normal, b + normal]), tint)
    draw_rect(Rect2(b.x - width * 0.5, b.y - 1.5, width, 4.0), body_color)

func _draw() -> void:
    draw_set_transform(Vector2.ZERO, 0.0, Vector2(facing, 1.0))
    var running := is_on_floor() and absf(velocity.x) > 18.0
    var airborne := not is_on_floor()
    var phase := animation_time * (13.5 if running else 4.0)
    var bob := sin(phase * 2.0) * 1.4 if running else sin(animation_time * 2.1) * 0.8
    var leg_swing := sin(phase) * 8.0 if running else 0.0
    var arm_swing := -leg_swing * 0.72
    var jump_pose := clampf(-velocity.y / 430.0, -0.4, 1.0) if airborne else 0.0
    var land_squash := 1.0 - (landing_timer / 0.12) * 0.12

    # Scarf and long split cloak, animated behind the runner.
    var wind := sin(animation_time * (16.0 if running else 3.0)) * (5.0 if running else 2.0)
    var cloak_points := PackedVector2Array([
        Vector2(-5, -17 + bob), Vector2(-13, -13 + bob),
        Vector2(-17 - wind * 0.25, -3 + bob),
        Vector2(-27 - wind, 5 + bob + jump_pose * 4.0),
        Vector2(-19 - wind * 0.7, 3 + bob),
        Vector2(-23 - wind * 0.8, 14 + bob),
        Vector2(-9, 8 + bob), Vector2(7, 5 + bob)
    ])
    draw_colored_polygon(cloak_points, cloak_color)
    draw_colored_polygon(PackedVector2Array([
        Vector2(-13, -10 + bob), Vector2(-20 - wind * 0.5, 4 + bob),
        Vector2(-11, 3 + bob), Vector2(-6, -5 + bob)
    ]), cloak_shadow)
    draw_line(Vector2(-10, -9 + bob), Vector2(-22 - wind, 7 + bob), trim_color, 2.0)

    # Rear arm.
    _draw_limb(Vector2(-7, -8 + bob), Vector2(-11 + arm_swing * 0.45, 2 + bob), 5.0, armor_color)

    # Animated legs with boots and small armor highlights.
    var hip_y := 8.0 + bob
    var left_knee := Vector2(-4 + leg_swing * 0.45, 17 + bob - absf(leg_swing) * 0.12 - jump_pose * 3.0)
    var left_foot := Vector2(-5 + leg_swing, 27 + bob - jump_pose * 5.0)
    var right_knee := Vector2(4 - leg_swing * 0.45, 17 + bob - absf(leg_swing) * 0.12 - jump_pose * 3.0)
    var right_foot := Vector2(5 - leg_swing, 27 + bob - jump_pose * 5.0)
    if airborne:
        left_knee = Vector2(-7, 15 + bob)
        left_foot = Vector2(-12, 22 + bob)
        right_knee = Vector2(6, 17 + bob)
        right_foot = Vector2(12, 21 + bob)
    _draw_limb(Vector2(-3, hip_y), left_knee, 6.0, body_color)
    _draw_limb(left_knee, left_foot, 6.0, armor_color)
    _draw_limb(Vector2(3, hip_y), right_knee, 6.0, body_color)
    _draw_limb(right_knee, right_foot, 6.0, armor_color)
    draw_rect(Rect2(left_foot.x - 5, left_foot.y - 1, 10, 4), Color("#090912"))
    draw_rect(Rect2(right_foot.x - 5, right_foot.y - 1, 10, 4), Color("#090912"))

    # Torso, chest plate, belt and shoulder armor.
    draw_rect(Rect2(-8, -13 + bob, 16, 22), body_color)
    draw_rect(Rect2(-7, -12 + bob, 14, 17), armor_color)
    draw_rect(Rect2(-5, -10 + bob, 10, 8), Color("#49344f"))
    draw_rect(Rect2(-2, -9 + bob, 3, 5), trim_color)
    draw_rect(Rect2(-8, 3 + bob, 16, 3), Color("#17101f"))
    draw_rect(Rect2(-2, 3 + bob, 4, 3), Color("#e8b65d"))
    draw_rect(Rect2(-10, -12 + bob, 5, 7), armor_color)
    draw_rect(Rect2(5, -12 + bob, 5, 7), armor_color)

    # Front arm swings opposite to the legs.
    _draw_limb(Vector2(7, -8 + bob), Vector2(10 + arm_swing * 0.45, 2 + bob), 5.0, armor_color)
    draw_rect(Rect2(7 + arm_swing * 0.45, 0 + bob, 5, 4), body_color)

    # Hood, face shadow, glowing eyes and scarf knot.
    draw_colored_polygon(PackedVector2Array([
        Vector2(-8, -15 + bob), Vector2(-7, -25 + bob),
        Vector2(-2, -29 + bob), Vector2(7, -25 + bob),
        Vector2(9, -15 + bob), Vector2(5, -10 + bob),
        Vector2(-6, -10 + bob)
    ]), Color("#191526"))
    draw_rect(Rect2(-6, -23 + bob, 12, 10), Color("#090912"))
    draw_rect(Rect2(-5, -19 + bob, 3, 2), eye_color)
    draw_rect(Rect2(2, -19 + bob, 3, 2), eye_color)
    draw_rect(Rect2(-8, -15 + bob, 16, 3), cloak_color)
    draw_rect(Rect2(-3, -13 + bob, 6, 3), trim_color)
    draw_rect(Rect2(-7, -26 + bob, 4, 2), Color("#665078"))
    draw_rect(Rect2(3, -26 + bob, 4, 2), Color("#665078"))

    # Distinct silhouette details for the eight selectable character forms.
    match skin_style:
        1: # Shadow: swept dark hood and cool rune
            draw_line(Vector2(-7, -26 + bob), Vector2(1, -31 + bob), trim_color, 2.0)
            draw_rect(Rect2(-1, -8 + bob, 3, 7), trim_color)
        2: # Hooded: deeper hood with violet edge
            draw_colored_polygon(PackedVector2Array([Vector2(-9, -16 + bob), Vector2(-11, -29 + bob), Vector2(-2, -34 + bob), Vector2(10, -27 + bob), Vector2(8, -15 + bob)]), cloak_shadow)
            draw_line(Vector2(-10, -27 + bob), Vector2(8, -27 + bob), trim_color, 2.0)
        3: # King: gold crown and royal shoulder mantle
            draw_colored_polygon(PackedVector2Array([Vector2(-8, -27 + bob), Vector2(-7, -34 + bob), Vector2(-3, -30 + bob), Vector2(0, -37 + bob), Vector2(3, -30 + bob), Vector2(7, -34 + bob), Vector2(8, -27 + bob)]), trim_color)
            draw_rect(Rect2(-8, -27 + bob, 16, 3), Color("#ffdf7b"))
            draw_rect(Rect2(-10, -11 + bob, 4, 5), trim_color)
            draw_rect(Rect2(6, -11 + bob, 4, 5), trim_color)
        4: # Mask: face plate and eye slit
            draw_rect(Rect2(-7, -22 + bob, 14, 8), armor_color)
            draw_rect(Rect2(-5, -19 + bob, 10, 2), eye_color)
            draw_line(Vector2(-6, -13 + bob), Vector2(6, -13 + bob), trim_color, 1.5)
        5: # Ghost: floating cyan aura wisps
            var aura := sin(animation_time * 5.0) * 2.0
            draw_arc(Vector2(0, -12 + bob), 18.0 + aura, -2.7, 2.7, 18, Color(0.3, 0.9, 1.0, 0.75), 2.0)
            draw_colored_polygon(PackedVector2Array([Vector2(-10, -4 + bob), Vector2(-17, 7 + bob + aura), Vector2(-8, 4 + bob)]), trim_color)
        6: # Blood: pale face mask and crimson marks
            draw_rect(Rect2(-6, -22 + bob, 12, 7), Color("#d8d8e8"))
            draw_rect(Rect2(-5, -19 + bob, 3, 2), eye_color)
            draw_rect(Rect2(2, -19 + bob, 3, 2), eye_color)
            draw_line(Vector2(-8, -8 + bob), Vector2(-14 - wind, 8 + bob), trim_color, 2.0)
        7: # Demon: horns and ember aura
            draw_colored_polygon(PackedVector2Array([Vector2(-7, -24 + bob), Vector2(-13, -34 + bob), Vector2(-4, -29 + bob), Vector2(-2, -24 + bob)]), trim_color)
            draw_colored_polygon(PackedVector2Array([Vector2(7, -24 + bob), Vector2(13, -34 + bob), Vector2(4, -29 + bob), Vector2(2, -24 + bob)]), trim_color)
            draw_arc(Vector2(0, -10 + bob), 20.0, 3.5, 5.9, 16, Color(1.0, 0.1, 0.15, 0.55), 2.0)
    draw_set_transform(Vector2.ZERO, 0.0, Vector2.ONE)

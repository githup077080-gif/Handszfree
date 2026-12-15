extends Node
func open_scene(scene_path: String) -> Error:
	if not ResourceLoader.exists(scene_path):
		push_error("Scene does not exist: %s" % scene_path)
		return ERR_FILE_NOT_FOUND
	return get_tree().change_scene_to_file(scene_path)

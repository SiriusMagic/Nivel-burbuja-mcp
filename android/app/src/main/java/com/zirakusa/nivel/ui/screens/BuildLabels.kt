package com.zirakusa.nivel.ui.screens

import com.zirakusa.nivel.R

// The words of «Calculadoras de obra» for each key of data/Build: a new calculator adds its keys here and in strings.xml.
// BuildScreenTest checks that none is missing.

/** Groups. */
internal val buildGroups: Map<String, Int> = mapOf(
    "areas" to R.string.bg_areas, "concrete" to R.string.bg_concrete, "electric" to R.string.bg_electric, "stairs" to R.string.bg_stairs, "walls" to R.string.bg_walls,
    "roof" to R.string.bg_roof, "masonry" to R.string.bg_masonry, "floors" to R.string.bg_floors, "paint" to R.string.bg_paint, "garden" to R.string.bg_garden,
    "plumbing" to R.string.bg_plumbing, "railing" to R.string.bg_railing, "fit" to R.string.bg_fit,
)

/** Calculators. */
internal val buildTitles: Map<String, Int> = mapOf(
    "area" to R.string.bc_area, "volume" to R.string.bc_volume, "slab" to R.string.bc_slab, "footing" to R.string.bc_footing, "column" to R.string.bc_column,
    "stairs" to R.string.bc_stairs, "studs" to R.string.bc_studs, "boards" to R.string.bc_boards, "pitch" to R.string.bc_pitch, "rafter" to R.string.bc_rafter,
    "roof_area" to R.string.bc_roof_area, "masonry" to R.string.bc_masonry, "tile" to R.string.bc_tile, "paint" to R.string.bc_paint, "gravel" to R.string.bc_gravel,
    "excavation" to R.string.bc_excavation, "balusters" to R.string.bc_balusters, "ohm" to R.string.bc_ohm, "power" to R.string.bc_power,
    "voltage_drop" to R.string.bc_voltage_drop, "conduit_fill" to R.string.bc_conduit_fill, "pipe_fall" to R.string.bc_pipe_fall, "offset" to R.string.bc_offset,
    "rolling_offset" to R.string.bc_rolling_offset, "parallel_bends" to R.string.bc_parallel_bends, "fits_door" to R.string.bc_fits_door,
    "fits_corner" to R.string.bc_fits_corner,
)

/** How each one is worked out. */
internal val buildFormulas: Map<String, Int> = mapOf(
    "area" to R.string.bf_area, "volume" to R.string.bf_volume, "slab" to R.string.bf_slab, "footing" to R.string.bf_footing, "column" to R.string.bf_column,
    "stairs" to R.string.bf_stairs, "studs" to R.string.bf_studs, "boards" to R.string.bf_boards, "pitch" to R.string.bf_pitch, "rafter" to R.string.bf_rafter,
    "roof_area" to R.string.bf_roof_area, "masonry" to R.string.bf_masonry, "tile" to R.string.bf_tile, "paint" to R.string.bf_paint, "gravel" to R.string.bf_gravel,
    "excavation" to R.string.bf_excavation, "balusters" to R.string.bf_balusters, "ohm" to R.string.bf_ohm, "power" to R.string.bf_power,
    "voltage_drop" to R.string.bf_voltage_drop, "conduit_fill" to R.string.bf_conduit_fill, "pipe_fall" to R.string.bf_pipe_fall, "offset" to R.string.bf_offset,
    "rolling_offset" to R.string.bf_rolling_offset, "parallel_bends" to R.string.bf_parallel_bends, "fits_door" to R.string.bf_fits_door,
    "fits_corner" to R.string.bf_fits_corner,
)

/** Fields and results. */
internal val buildLabels: Map<String, Int> = mapOf(
    "shape" to R.string.bl_shape, "length" to R.string.bl_length, "width" to R.string.bl_width, "diameter" to R.string.bl_diameter, "inner" to R.string.bl_inner,
    "base_a" to R.string.bl_base_a, "base_b" to R.string.bl_base_b, "height" to R.string.bl_height, "thickness" to R.string.bl_thickness, "waste" to R.string.bl_waste,
    "bag_yield" to R.string.bl_bag_yield, "depth" to R.string.bl_depth, "count" to R.string.bl_count, "side" to R.string.bl_side, "rise" to R.string.bl_rise,
    "riser" to R.string.bl_riser, "tread" to R.string.bl_tread, "spacing" to R.string.bl_spacing, "corners" to R.string.bl_corners, "doors" to R.string.bl_doors,
    "plates" to R.string.bl_plates, "sides" to R.string.bl_sides, "openings" to R.string.bl_openings, "sheet_height" to R.string.bl_sheet_height,
    "sheet_width" to R.string.bl_sheet_width, "run" to R.string.bl_run, "span" to R.string.bl_span, "pitch12" to R.string.bl_pitch12, "overhang" to R.string.bl_overhang,
    "ridge" to R.string.bl_ridge, "pack" to R.string.bl_pack, "unit_length" to R.string.bl_unit_length, "unit_height" to R.string.bl_unit_height,
    "joint" to R.string.bl_joint, "tile_length" to R.string.bl_tile_length, "tile_width" to R.string.bl_tile_width, "per_box" to R.string.bl_per_box,
    "coats" to R.string.bl_coats, "coverage" to R.string.bl_coverage, "density" to R.string.bl_density, "batter" to R.string.bl_batter, "swell" to R.string.bl_swell,
    "bar" to R.string.bl_bar, "max_gap" to R.string.bl_max_gap, "volts" to R.string.bl_volts, "amps" to R.string.bl_amps, "ohms" to R.string.bl_ohms,
    "watts" to R.string.bl_watts, "phase" to R.string.bl_phase, "factor" to R.string.bl_factor, "gauge" to R.string.bl_gauge, "ohms_kft" to R.string.bl_ohms_kft,
    "size" to R.string.bl_size, "wire1" to R.string.bl_wire1, "diameter1" to R.string.bl_diameter1, "count1" to R.string.bl_count1, "wire2" to R.string.bl_wire2,
    "diameter2" to R.string.bl_diameter2, "count2" to R.string.bl_count2, "slope" to R.string.bl_slope, "offset" to R.string.bl_offset, "angle" to R.string.bl_angle,
    "roll" to R.string.bl_roll, "radius" to R.string.bl_radius, "door_width" to R.string.bl_door_width, "door_height" to R.string.bl_door_height,
    "hall_a" to R.string.bl_hall_a, "hall_b" to R.string.bl_hall_b, "ceiling" to R.string.bl_ceiling, "area" to R.string.bl_area, "perimeter" to R.string.bl_perimeter,
    "volume" to R.string.bl_volume, "litres" to R.string.bl_litres, "bags" to R.string.bl_bags, "risers" to R.string.bl_risers, "riser_real" to R.string.bl_riser_real,
    "treads" to R.string.bl_treads, "stringer" to R.string.bl_stringer, "comfort" to R.string.bl_comfort, "studs" to R.string.bl_studs,
    "plate_length" to R.string.bl_plate_length, "sheets" to R.string.bl_sheets, "percent" to R.string.bl_percent, "per12" to R.string.bl_per12,
    "rafter" to R.string.bl_rafter, "rafter_total" to R.string.bl_rafter_total, "ridge_height" to R.string.bl_ridge_height, "packs" to R.string.bl_packs,
    "units" to R.string.bl_units, "mortar" to R.string.bl_mortar, "tiles" to R.string.bl_tiles, "boxes" to R.string.bl_boxes, "grout" to R.string.bl_grout,
    "paint" to R.string.bl_paint, "weight" to R.string.bl_weight, "loose" to R.string.bl_loose, "top_length" to R.string.bl_top_length,
    "top_width" to R.string.bl_top_width, "bars" to R.string.bl_bars, "gap" to R.string.bl_gap, "step" to R.string.bl_step, "kva" to R.string.bl_kva,
    "drop" to R.string.bl_drop, "end_volts" to R.string.bl_end_volts, "drop_ok" to R.string.bl_drop_ok, "fill" to R.string.bl_fill, "limit" to R.string.bl_limit,
    "fill_ok" to R.string.bl_fill_ok, "most" to R.string.bl_most, "fall" to R.string.bl_fall, "travel" to R.string.bl_travel, "multiplier" to R.string.bl_multiplier,
    "true_offset" to R.string.bl_true_offset, "turn" to R.string.bl_turn, "last_radius" to R.string.bl_last_radius, "first_arc" to R.string.bl_first_arc,
    "last_arc" to R.string.bl_last_arc, "arc_step" to R.string.bl_arc_step, "fits" to R.string.bl_fits, "spare" to R.string.bl_spare, "missing" to R.string.bl_missing,
    "longest" to R.string.bl_longest,
)

/** Options of a choice; the ones missing here (gauges, sizes) are shown as they are. */
internal val buildOptions: Map<String, Int> = mapOf(
    "rectangle" to R.string.bo_rectangle, "circle" to R.string.bo_circle, "ring" to R.string.bo_ring, "trapezoid" to R.string.bo_trapezoid, "box" to R.string.bo_box,
    "cylinder" to R.string.bo_cylinder, "cone" to R.string.bo_cone, "round" to R.string.bo_round, "square" to R.string.bo_square, "single" to R.string.bo_single,
    "three" to R.string.bo_three, "other" to R.string.bo_other,
)

/** Sentences: result key + value. */
internal val buildVerdicts: Map<String, Int> = mapOf(
    "fits_0" to R.string.bv_fits_0, "fits_1" to R.string.bv_fits_1, "fits_2" to R.string.bv_fits_2, "drop_ok_0" to R.string.bv_drop_ok_0,
    "drop_ok_1" to R.string.bv_drop_ok_1, "fill_ok_0" to R.string.bv_fill_ok_0, "fill_ok_1" to R.string.bv_fill_ok_1,
)

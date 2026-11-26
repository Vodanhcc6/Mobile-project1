package com.example.hcmusroommap.ui

import com.example.hcmusroommap.domain.FilterCriteria

fun activeFilterCount(f: FilterCriteria): Int = f.buildingIds.size + f.types.size + f.statuses.size

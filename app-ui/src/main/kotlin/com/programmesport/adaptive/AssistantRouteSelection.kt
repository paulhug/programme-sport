package com.programmesport.adaptive

import com.programmesport.*

/** One rendered operation, exact request and exact candidate; no ID-only or current-selection shortcut. */
internal fun selectAssistantRoute(controller: RouteController, route: RunningRoute,
    expected: RouteRequest?, operation: RouteOperation?): Boolean {
    if (expected == null || !controller.isCurrent(operation) || controller.requestFor(operation) != expected ||
        route.id !in controller.state.value.currentRouteIds) return false
    controller.select(route, operation)
    return controller.isCurrent(operation) && controller.state.value.selected == route && controller.plannedRequest() == expected
}

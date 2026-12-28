package com.zirakusa.nivel.ui

import com.zirakusa.nivel.data.Shapes

/**
 * Every tool on the «Herramientas» grid, in its group: where it opens (a tab, a page or a Metro AR mode). The grid
 * draws each one's own picture ([com.zirakusa.nivel.ui.screens.ToolGlyph]) with its name and a short example.
 */
enum class Tool(val group: Group, val tab: Tab? = null, val page: Page? = null, val ar: Shapes.Kind? = null) {
    LEVEL(Group.LEVEL, tab = Tab.LEVEL), PLUMB(Group.LEVEL, tab = Tab.PLUMB), INCLINE(Group.LEVEL, tab = Tab.INCLINE),
    HORIZON(Group.LEVEL), RULER(Group.MEASURE, tab = Tab.RULER), METRO(Group.MEASURE),
    AREA(Group.MEASURE, page = Page.AREA), ROOM(Group.MEASURE, page = Page.ROOM), PLAN(Group.MEASURE, page = Page.PLAN),
    AR_LINE(Group.AR, ar = Shapes.Kind.LINE), AR_HEIGHT(Group.AR, ar = Shapes.Kind.HEIGHT), AR_ANGLE(Group.AR, ar = Shapes.Kind.ANGLE),
    AR_DISTANCE(Group.AR, ar = Shapes.Kind.DISTANCE), AR_POLYLINE(Group.AR, ar = Shapes.Kind.POLYLINE),
    AR_RECTANGLE(Group.AR, ar = Shapes.Kind.RECTANGLE), AR_CIRCLE(Group.AR, ar = Shapes.Kind.CIRCLE),
    AR_AREA(Group.AR, ar = Shapes.Kind.AREA), AR_VOLUME(Group.AR, ar = Shapes.Kind.VOLUME),
    EMT(Group.BUILD, page = Page.EMT),
    CALC(Group.WORKSHOP, page = Page.CALC), CONVERT(Group.WORKSHOP, page = Page.CONVERT), BOARDS(Group.WORKSHOP, page = Page.BOARDS),
    SHEETS(Group.WORKSHOP, page = Page.SHEETS), MITER(Group.WORKSHOP, page = Page.MITER), PHOTO(Group.WORKSHOP, page = Page.PHOTO),
    SONAR(Group.LAB, page = Page.SONAR), QUAKE(Group.LAB, page = Page.QUAKE), MOTOR(Group.LAB, page = Page.MOTOR),
    AIR(Group.LAB, page = Page.AIR), SCOPE(Group.LAB, page = Page.SCOPE), MOTION(Group.LAB, page = Page.MOTION),
    PROJECTS(Group.KEEP, page = Page.PROJECTS), MATERIALS(Group.KEEP, page = Page.MATERIALS),
    FORMS(Group.KEEP, page = Page.FORMS), CAPTURES(Group.KEEP, page = Page.CAPTURES), MEASUREMENTS(Group.KEEP, page = Page.MEASUREMENTS);

    enum class Group { BUILD, LEVEL, MEASURE, AR, WORKSHOP, LAB, KEEP }
}

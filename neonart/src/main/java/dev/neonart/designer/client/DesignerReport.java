package dev.neonart.designer.client;

import dev.neonart.designer.rules.TimingWords;

/**
 * What a play test reads of the designer open now ({@link DesignerScreen#report}), the screen's units GUI-scaled: the
 * screen's size, the grid's top left corner and the units a pixel takes, the design's size in pixels, the first
 * swatch's top left and the step to the next, the tool, the design's tubes and points, the points of the tube being
 * drawn, the tube selected and its points (x,y each, ~ after a smooth one), the color, the thickness, backing,
 * switching and frame ({@link FramePart#report}), the size picker's top left and cell (x,y,cell) while it is open, the
 * hint's rows, widest line and top (rows,widest,top), the title's span and the room for it between the buttons
 * (left,right,from,to; the span 0,0 where it is left out), whether the size is fixed, as a placed sign's is, the shape
 * in hand, the shapes panel's top left and cell (x,y,cell) while it is open, the hint's words as last drawn, the
 * widgets hidden, as the size picker hides those it lies over, by their labels, the widgets shown, by theirs, the text
 * typed on the board for the text tool, its letters' height and their font, where it stands and whether it sets there
 * (x,y,fit), typed or waiting for the text tool under another, or else where a click would put a caret (x,y,caret)
 * while the mouse is over the grid with the tool, where the text typed stands and its caret's line and column
 * (x,y,row,column) while it is typed, and its caret on the screen as last drawn, shown or blinked off (x,top,bottom,
 * ,stub for the stub at the board's top or bottom, and ,off where it was blinked off), the next tube's effect, each
 * tube's effect in order, the next tube's timing and each tube's in order ({@link TimingWords#reported}), the library
 * panel's designs by name (a template's marked *) and its top left, a card's width, rows scrolled and shown, cards to a
 * row and the steps from card to card across and down (x,y,card,scroll,rows,across,stepX,stepY) and its tab while it is
 * open, the bill in survival ({@link BillRow#report}) and where its icons lie, the tick of the game's clock the picture
 * was painted at, and how many points the picture shows, the tube being drawn reaching where a click would lay its
 * next, and the tube a click would select with Edit in hand under the mouse, -1 for none, how the tube selected shows:
 * by the dragged point's handle alone (dragged), carried, by its handles, by brackets, or empty for none; every tube
 * selected, in order, as 0,2; each button shown's face ({@link NeonButton#face}), split by |; and the tubes floating to
 * be pasted, how far across and up from where they were copied, whether they paste there and how many
 * (across,up,fit,tubes), or empty while none float; the hours the design is lit (from-to, 0-0 all day); and while the
 * day's dial is open, the hours it shows (from-to, then after a colon the end a drag holds, slid, pressed, preview or
 * the end focused, as {@link DayDialPart#report} says) and where it stands (left,top,middleX,middleY), split by @,
 * empty while it is shut.
 */
public record DesignerReport(int screenWidth, int screenHeight, int gridLeft, int gridTop, int scale, int pixelsAcross,
    int pixelsUp, int paletteLeft, int paletteTop, int swatchStep, String tool, int tubes, int points, int drawing,
    int selected, String selectedPoints, String color, String thickness, String backing,
    String switching, String frame, String picker, String hint, String title, String room, boolean sizeFixed,
    String holding,
    String shapes, String said, String hidden, String widgets, String crowded, String menu, String line,
    int letters, String font, String lettering, String typing, String caret,
    String effect, String effects, String timing, String timings, String library, String libraryPanel,
    String libraryTab, String bill, String billAt,
    long painted, int shownPoints, int hoveredTube, String marked, String chosen, String faces, String floating,
    String hours, String dial) {
}

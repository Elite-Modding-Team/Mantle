package slimeknights.mantle.client.gui.book;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.text.TextFormatting;
import org.apache.commons.io.IOUtils;
import net.minecraftforge.fml.client.config.GuiUtils;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import slimeknights.mantle.Mantle;
import slimeknights.mantle.client.book.data.element.TextData;

import javax.annotation.Nonnull;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

@SideOnly(Side.CLIENT)
public class TextDataRenderer {
  /**
   * @deprecated Call drawText with tooltip param and then call drawTooltip separately on the tooltip layer to prevent overlap
   */
  public static String drawText(int x, int y, int boxWidth, int boxHeight, TextData[] data, int mouseX, int mouseY, FontRenderer fr) {
    List<String> tooltip = new ArrayList<String>();
    String action = drawText(x, y, boxWidth, boxHeight, data, mouseX, mouseY, fr, tooltip);

    if(tooltip.size() > 0) {
      drawTooltip(tooltip, mouseX, mouseY, fr);
    }

    return action;
  }

  public static String drawText(int x, int y, int boxWidth, int boxHeight, TextData[] data, int mouseX, int mouseY, FontRenderer fr, @Nonnull List<String> tooltip) {
    String action = "";

    int atX = x;
    int atY = y;

    float prevScale = 1.F;

    for(TextData item : data) {
      int box1X, box1Y, box1W = 9999, box1H = y + fr.FONT_HEIGHT;
      int box2X, box2Y = 9999, box2W, box2H;
      int box3X = 9999, box3Y = 9999, box3W, box3H;

      if(item == null || item.text == null || item.text.isEmpty()) {
        continue;
      }
      if(item.text.equals("\n")) {
        atX = x;
        atY += fr.FONT_HEIGHT;
        continue;
      }

      if(item.paragraph) {
        atX = x;
        atY += fr.FONT_HEIGHT * 2 * prevScale;
      }

      prevScale = item.scale;

      String modifiers = "";

      modifiers += TextFormatting.getValueByName(item.color);

      if(item.bold) {
        modifiers += TextFormatting.BOLD;
      }
      if(item.italic) {
        modifiers += TextFormatting.ITALIC;
      }
      if(item.underlined) {
        modifiers += TextFormatting.UNDERLINE;
      }
      if(item.strikethrough) {
        modifiers += TextFormatting.STRIKETHROUGH;
      }
      if(item.obfuscated) {
        modifiers += TextFormatting.OBFUSCATED;
      }

      String text = translateString(item.text);

      String[] split = cropStringBySize(text, modifiers, boxWidth, boxHeight - (atY - y), boxWidth - (atX - x), fr, item.scale);

      box1X = atX;
      box1Y = atY;
      box2X = x;
      box2W = x + boxWidth;

      for(int i = 0; i < split.length; i++) {
        if(i == split.length - 1) {
          box3X = atX;
          box3Y = atY;
        }

        String s = split[i];
        drawScaledString(fr, modifiers + s, atX, atY, 0, item.dropshadow, item.scale);

        if(i < split.length - 1) {
          atY += fr.FONT_HEIGHT;
          atX = x;
        }

        if(i == 0) {
          box2Y = atY;

          if(atX == x) {
            box1W = x + boxWidth;
          } else {
            box1W = atX;
          }
        }
      }

      box2H = atY;

      atX += fr.getStringWidth(split[split.length - 1]) * item.scale;
      if(atX - x >= boxWidth) {
        atX = x;
        atY += fr.FONT_HEIGHT * item.scale;
      }

      box3W = atX;
      box3H = (int) (atY + fr.FONT_HEIGHT * item.scale);

      if(item.tooltip != null && item.tooltip.length > 0) {
        // Uncomment to render bounding boxes for event handling
        /*drawGradientRect(box1X, box1Y, box1W, box1H, 0xFF00FF00, 0xFF00FF00);
        drawGradientRect(box2X, box2Y, box2W, box2H, 0xFFFF0000, 0xFFFF0000);
        drawGradientRect(box3X, box3Y, box3W, box3H, 0xFF0000FF, 0xFF0000FF);
        drawGradientRect(mouseX, mouseY, mouseX + 5, mouseY + 5, 0xFFFF00FF, 0xFFFFFF00);*/

        if((mouseX >= box1X && mouseX <= box1W && mouseY >= box1Y && mouseY <= box1H && box1X != box1W && box1Y != box1H) || (mouseX >= box2X && mouseX <= box2W && mouseY >= box2Y && mouseY <= box2H && box2X != box2W && box2Y != box2H) || (mouseX >= box3X && mouseX <= box3W && mouseY >= box3Y && mouseY <= box3H && box3X != box3W && box1Y != box3H)) {
          tooltip.addAll(Arrays.asList(item.tooltip));
        }
      }

      if(item.action != null && !item.action.isEmpty()) {
        if((mouseX >= box1X && mouseX <= box1W && mouseY >= box1Y && mouseY <= box1H && box1X != box1W && box1Y != box1H) || (mouseX >= box2X && mouseX <= box2W && mouseY >= box2Y && mouseY <= box2H && box2X != box2W && box2Y != box2H) || (mouseX >= box3X && mouseX <= box3W && mouseY >= box3Y && mouseY <= box3H && box3X != box3W && box1Y != box3H)) {
          action = item.action;
        }
      }

      if(atY >= y + boxHeight) {
        fr.drawString("...", atX, atY, 0, item.dropshadow);
        break;
      }
      y = atY;
    }

    if(GuiBook.debug && action != null && !action.isEmpty()) {
      tooltip.add("");
      tooltip.add(TextFormatting.GRAY + "Action: " + action);
    }

    return action;
  }

  public static String translateString(String s) {
    s = s.replace("$$(", "$\0(").replace(")$$", ")\0$");

    while(s.contains("$(") && s.contains(")$") && s.indexOf("$(") < s.indexOf(")$")) {
      String loc = s.substring(s.indexOf("$(") + 2, s.indexOf(")$"));
      s = s.replace("$(" + loc + ")$", I18n.format(loc));
    }

    if(s.indexOf("$(") > s.indexOf(")$") || s.contains(")$")) {
      Mantle.logger
          .error("[Books] [TextDataRenderer] Detected unbalanced localization symbols \"$(\" and \")$\" in string: \"" + s + "\".");
    }

    return s.replace("$\0(", "$(").replace(")\0$", ")$");
  }

  /**
   * Gets the width of a text as the book wraps it, see {@link #getDrawnCharWidth(FontRenderer, char)}
   * @param text  Text to measure
   * @param fr    Font renderer used to draw the text
   * @return Width of the text in units, without scale
   */
  public static float getDrawnWidth(String text, FontRenderer fr) {
    float width = 0;
    boolean bold = false;
    for(int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if(c == '\u00a7') {
        if(i + 1 < text.length()) {
          bold = isBoldAfter(bold, text.charAt(++i));
        }
      } else {
        width += getDrawnCharWidth(fr, c);
        if(bold) {
          width += 1;
        }
      }
    }
    return width;
  }

  public static String[] cropStringBySize(String s, String modifiers, int width, int height, FontRenderer fr, float scale) {
    return cropStringBySize(s, modifiers, width, height, width, fr, scale);
  }

  /** Location of the glyph widths table of the default font */
  private static final ResourceLocation GLYPH_SIZES = new ResourceLocation("minecraft", "font/glyph_sizes.bin");
  /** Glyph widths table, null if it could not be loaded */
  private static byte[] glyphSizes = null;
  /** Range of the color markers written by CustomFontColor, three characters each holding a red, green or blue value */
  private static final char COLOR_MARKER_START = '\ue700';
  private static final char COLOR_MARKER_END = '\ue7ff';

  /**
   * Checks if a character is part of a color marker
   * @param c  Character to check
   * @return True if the character is a color marker
   */
  private static boolean isColorMarker(char c) {
    return c >= COLOR_MARKER_START && c <= COLOR_MARKER_END;
  }

  /**
   * Loads the glyph widths table from the active resources, called on each resource reload
   * @param manager  Resource manager to read the table from
   */
  public static void loadGlyphSizes(IResourceManager manager) {
    glyphSizes = null;
    try(InputStream stream = manager.getResource(GLYPH_SIZES).getInputStream()) {
      byte[] bytes = IOUtils.toByteArray(stream);
      if(bytes.length == 65536) {
        glyphSizes = bytes;
      }
    } catch(IOException e) {
      Mantle.logger.error("[Books] [TextDataRenderer] Could not load the glyph widths table, book text may wrap past the page edge.", e);
    }
  }

  /**
   * Gets the width of a character as the book draws it, see {@link #getGlyphAdvance(char)}
   * @param fr  Font renderer used to draw the text
   * @param c   Character to measure, format codes must be skipped by the caller
   * @return Width of the character in units
   */
  private static float getDrawnCharWidth(FontRenderer fr, char c) {
    if(glyphSizes == null || !fr.getUnicodeFlag()) {
      return Math.max(0, fr.getCharWidth(c));
    }
    return getGlyphAdvance(c);
  }

  /**
   * Gets the advance of a character in whole units, as the vanilla Unicode font renderer moves from one character to the next.
   * Drawing and layout both use these units, so the text does not depend on the font renderer used to draw it.
   * @param c  Character to measure
   * @return Advance of the character in whole units
   */
  private static int getGlyphAdvance(char c) {
    if(c == ' ' || c == 160) {
      return 4;
    }
    int size = glyphSizes[c] & 0xFF;
    if(size == 0) {
      return 0;
    }
    int start = size >>> 4;
    int end = (size & 15) + 1;
    return (int) ((end - start) / 2f + 1);
  }

  /**
   * Gets whether bold is active after a format code: the bold code turns it on, a color or the reset code turns it off
   * @param bold  Bold state before the code
   * @param code  Character after the section sign
   * @return Bold state after the code
   */
  private static boolean isBoldAfter(boolean bold, char code) {
    char lower = Character.toLowerCase(code);
    if(lower == 'l') {
      return true;
    }
    if("kmno".indexOf(lower) >= 0) {
      return bold;
    }
    return false;
  }

  /**
   * Gets whether bold is active after a string of format codes
   * @param codes  String of format codes, such as the modifiers of a text
   * @param bold   Bold state before the codes
   * @return Bold state after the codes
   */
  private static boolean isBoldAfterCodes(String codes, boolean bold) {
    for(int i = 0; i + 1 < codes.length(); i++) {
      if(codes.charAt(i) == '\u00a7') {
        bold = isBoldAfter(bold, codes.charAt(++i));
      }
    }
    return bold;
  }

  public static String[] cropStringBySize(String s, String modifiers, int width, int height, int firstWidth, FontRenderer fr, float scale) {
    int curWidth = 0;
    int curHeight = (int) (fr.FONT_HEIGHT * scale);
    boolean baseBold = isBoldAfterCodes(modifiers, false);
    boolean bold = baseBold;

    for(int i = 0; i < s.length(); i++) {
      float charWidth = 0;
      char c = s.charAt(i);
      if(c == '\u00a7') {
        if(i + 1 < s.length()) {
          bold = isBoldAfter(bold, s.charAt(i + 1));
        }
      } else if(i == 0 || s.charAt(i - 1) != '\u00a7') {
        charWidth = getDrawnCharWidth(fr, c);
        if(bold) {
          charWidth += 1;
        }
      }
      curWidth += charWidth * scale;

      if(s.charAt(i) == '\n' || (curHeight == (int) (fr.FONT_HEIGHT * scale) && curWidth > firstWidth) || (curHeight != (int) (fr.FONT_HEIGHT * scale) && curWidth > width)) {
        int oldI = i;
        while(i >= 0 && s.charAt(i) != ' ') {
          i--;
        }
        if(i <= 0) {
          i = oldI;
        }

        s = s.substring(0, i).trim() + "\r" + s.substring(i + (i == oldI ? 0 : 1)).trim();

        curWidth = 0;
        bold = baseBold;
        curHeight += fr.FONT_HEIGHT * scale;

        if(curHeight >= height) {
          return s.substring(0, i).trim().split("\r");
        }
      }
    }

    return s.split("\r");
  }

  //BEGIN METHODS FROM GUI
  public static void drawTooltip(List<String> textLines, int mouseX, int mouseY, FontRenderer font) {
    GuiUtils.drawHoveringText(textLines, mouseX, mouseY, GuiBook.PAGE_WIDTH, GuiBook.PAGE_HEIGHT, GuiBook.PAGE_WIDTH, font);
    RenderHelper.disableStandardItemLighting();
  }

  public static void drawScaledString(FontRenderer font, String text, float x, float y, int color, boolean dropShadow, float scale) {
    GlStateManager.pushMatrix();
    GlStateManager.translate(x, y, 0);
    GlStateManager.scale(scale, scale, 1F);
    if(glyphSizes != null && font.getUnicodeFlag()) {
      drawGlyphs(font, text, color, dropShadow);
    } else {
      font.drawString(text, 0, 0, color, dropShadow);
    }
    GlStateManager.popMatrix();
  }

  /**
   * Draws a part of a Unicode text, see {@link #drawGlyphs(FontRenderer, String, int, boolean, GlyphDrawer)}
   */
  @FunctionalInterface
  public interface GlyphDrawer {
    void draw(String text, int x, int color, boolean dropShadow);
  }

  /**
   * Checks if a font renderer draws Unicode text with the glyph widths, see {@link #drawString(FontRenderer, String, float, float, int, boolean)}
   * @param font  Font renderer used to draw the text
   * @return True if the text is drawn one character at a time
   */
  public static boolean canDrawGlyphs(FontRenderer font) {
    return glyphSizes != null && font.getUnicodeFlag();
  }

  private static void drawGlyphs(FontRenderer font, String text, int color, boolean dropShadow) {
    drawGlyphs(font, text, color, dropShadow, (part, x, partColor, shadow) -> font.drawString(part, x, 0, partColor, shadow));
  }

  /**
   * Draws a Unicode text one character at a time, each one at the whole unit position used by {@link #getGlyphAdvance(char)}.
   * Drawing the whole text at once lets some font renderers keep the fraction of each advance, which moves the letters away from the layout.
   * Color markers are not drawn, the color they set is passed to each character instead, as each draw call starts from the default color.
   * @param font        Font renderer used to draw the text
   * @param text        Text to draw, with its format codes
   * @param color       Default color of the text
   * @param dropShadow  Whether to draw the shadow
   * @param drawer      Draws each part of the text at its position
   */
  public static void drawGlyphs(FontRenderer font, String text, int color, boolean dropShadow, GlyphDrawer drawer) {
    String colorCode = "";
    StringBuilder styles = new StringBuilder();
    boolean hasMarker = false;
    int markerColor = 0;
    int markerCount = 0;
    int markerRed = 0;
    int markerGreen = 0;
    boolean bold = false;
    int posX = 0;
    for(int i = 0; i < text.length(); i++) {
      char c = text.charAt(i);
      if(c == '\u00a7') {
        if(i + 1 < text.length()) {
          char code = Character.toLowerCase(text.charAt(++i));
          if("klmno".indexOf(code) >= 0) {
            styles.append('\u00a7').append(code);
          } else {
            styles.setLength(0);
            colorCode = "";
            hasMarker = false;
            if(code != 'r') {
              colorCode = "\u00a7" + (Character.digit(code, 16) >= 0 ? code : 'f');
            }
          }
          bold = isBoldAfter(bold, code);
        }
        continue;
      }
      if(isColorMarker(c)) {
        if(bold) {
          posX += 1;
        }
        int value = c & 0xFF;
        if(markerCount == 0) {
          markerRed = value;
        } else if(markerCount == 1) {
          markerGreen = value;
        } else {
          markerColor = 0xFF000000 | markerRed << 16 | markerGreen << 8 | value;
          hasMarker = true;
          colorCode = "";
        }
        markerCount = (markerCount + 1) % 3;
        continue;
      }
      markerCount = 0;
      drawer.draw((hasMarker ? "" : colorCode) + styles + c, posX, hasMarker ? markerColor : color, dropShadow);
      posX += getGlyphAdvance(c) + (bold ? 1 : 0);
    }
  }

  /**
   * Draws a text at a position, with the character positions used by {@link #getDrawnWidth(String, FontRenderer)}
   * @param font        Font renderer used to draw the text
   * @param text        Text to draw, with its format codes
   * @param x           X position of the text
   * @param y           Y position of the text
   * @param color       Color of the text
   * @param dropShadow  Whether to draw the shadow
   */
  public static void drawString(FontRenderer font, String text, float x, float y, int color, boolean dropShadow) {
    if(glyphSizes != null && font.getUnicodeFlag()) {
      GlStateManager.pushMatrix();
      GlStateManager.translate(x, y, 0);
      drawGlyphs(font, text, color, dropShadow);
      GlStateManager.popMatrix();
    } else {
      font.drawString(text, x, y, color, dropShadow);
    }
  }

  private static void drawGradientRect(int left, int top, int right, int bottom, int startColor, int endColor) {
    float f = (float) (startColor >> 24 & 255) / 255.0F;
    float f1 = (float) (startColor >> 16 & 255) / 255.0F;
    float f2 = (float) (startColor >> 8 & 255) / 255.0F;
    float f3 = (float) (startColor & 255) / 255.0F;
    float f4 = (float) (endColor >> 24 & 255) / 255.0F;
    float f5 = (float) (endColor >> 16 & 255) / 255.0F;
    float f6 = (float) (endColor >> 8 & 255) / 255.0F;
    float f7 = (float) (endColor & 255) / 255.0F;
    GlStateManager.disableTexture2D();
    GlStateManager.disableAlpha();
    GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
    GlStateManager.shadeModel(7425);
    Tessellator tessellator = Tessellator.getInstance();
    BufferBuilder vertexBuffer = tessellator.getBuffer();
    vertexBuffer.begin(7, DefaultVertexFormats.POSITION_COLOR);
    vertexBuffer.pos((double) right, (double) top, 0D).color(f1, f2, f3, f).endVertex();
    vertexBuffer.pos((double) left, (double) top, 0D).color(f1, f2, f3, f).endVertex();
    vertexBuffer.pos((double) left, (double) bottom, 0D).color(f5, f6, f7, f4).endVertex();
    vertexBuffer.pos((double) right, (double) bottom, 0D).color(f5, f6, f7, f4).endVertex();
    tessellator.draw();
    GlStateManager.shadeModel(7424);
    GlStateManager.enableAlpha();
    GlStateManager.enableTexture2D();
  }
  //END METHODS FROM GUI
}

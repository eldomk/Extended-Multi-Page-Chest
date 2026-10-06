from PIL import Image, ImageDraw

# 512x512キャンバス
img = Image.new("RGBA", (512, 512), (0, 0, 0, 0))
draw = ImageDraw.Draw(img)

W, H = 256, 276
bg_color = (198, 198, 198, 255) # バニラグレー
BLACK = (0, 0, 0, 255)
WHITE = (255, 255, 255, 255)
SHADOW = (85, 85, 85, 255)

# 1. 全体をバニラグレーで塗りつぶす（枠内）
draw.rectangle([0, 0, W-1, H-1], fill=bg_color)

# 2. 完璧な1pxの黒枠を描画（四隅の頂点だけは後で透明にします）
draw.line([(1, 0), (W-2, 0)], fill=BLACK) # 上
draw.line([(1, H-1), (W-2, H-1)], fill=BLACK) # 下
draw.line([(0, 1), (0, H-2)], fill=BLACK) # 左
draw.line([(W-1, 1), (W-1, H-2)], fill=BLACK) # 右

# 3. ハイライト（白）と影（濃いグレー）を描画
# 【重要】バニラの仕様に忠実に、四隅から1px離した位置から線を引く！
draw.line([(2, 1), (W-3, 1)], fill=WHITE) # 上ハイライト
draw.line([(1, 2), (1, H-3)], fill=WHITE) # 左ハイライト
draw.line([(2, H-2), (W-3, H-2)], fill=SHADOW) # 下影
draw.line([(W-2, 2), (W-2, H-3)], fill=SHADOW) # 右影

# 4. 四隅の処理（外側を削り、内側に食い込ませる丸みの正体）
# (1,1) や (W-2, 1) などの内側の角には色を塗らないことで、
# 1の工程で塗った bg_color がそのまま残り、バニラ特有の丸みになります。
img.putpixel((0, 0), (0, 0, 0, 0))       # 左上を透明に
img.putpixel((W-1, 0), (0, 0, 0, 0))     # 右上を透明に
img.putpixel((0, H-1), (0, 0, 0, 0))     # 左下を透明に
img.putpixel((W-1, H-1), (0, 0, 0, 0))   # 右下を透明に

# --- スロット描画関数（これもバニラ仕様に調整） ---
def draw_slot(x, y):
    sx, sy = x - 1, y - 1
    # 16x16の背景色
    draw.rectangle([sx+1, sy+1, sx+16, sy+16], fill=(139, 139, 139, 255))
    # 上と左の影
    draw.line([(sx, sy), (sx+16, sy)], fill=(55, 55, 55, 255))
    draw.line([(sx, sy), (sx, sy+16)], fill=(55, 55, 55, 255))
    # 下と右のハイライト
    draw.line([(sx+1, sy+17), (sx+17, sy+17)], fill=(255, 255, 255, 255))
    draw.line([(sx+17, sy+1), (sx+17, sy+17)], fill=(255, 255, 255, 255))

# --- チェストのスロット (13x9) ---
for row in range(9):
    for col in range(13):
        draw_slot(11 + col * 18, 18 + row * 18)

# --- プレイヤーインベントリ ---
for row in range(3):
    for col in range(9):
        draw_slot(47 + col * 18, 194 + row * 18)

# --- ホットバー ---
for col in range(9):
    draw_slot(47 + col * 18, 252)

img.save("multi_page_chest.png")
print("✅ 完璧なバニラ仕様のテクスチャを再生成しました！: multi_page_chest.png")

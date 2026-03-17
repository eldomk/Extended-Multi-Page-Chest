from PIL import Image, ImageDraw

# カラー定義（ダイヤの青、ハイライト、木の色、影、ラッチ）
DIAMOND_COLOR = (0, 255, 255, 255) # 明るい青
DIAMOND_HIGHLIGHT = (180, 255, 255, 255) # ほぼ白に近い青
WOOD_COLOR = (119, 78, 48, 255) # バニラ風の木
WOOD_SHADOW = (86, 56, 35, 255) # 影
LATCH_COLOR = (255, 255, 255, 255) # 白いラッチ
BLACK = (0, 0, 0, 255)

# テクスチャを生成して保存する関数
def generate_chest_texture(filename, mode="front"):
    # 16x16の透明キャンバス
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # 1. 木のベース
    draw.rectangle([0, 0, 15, 15], fill=WOOD_COLOR)

    # 2. ダイヤの縁取り (1px)
    draw.rectangle([0, 0, 15, 15], outline=DIAMOND_COLOR, width=1)
    
    # 3. 縁取りのハイライト（左と上）
    for i in range(1, 15):
        img.putpixel((1, i), DIAMOND_HIGHLIGHT)
        img.putpixel((i, 1), DIAMOND_HIGHLIGHT)
    
    # モードごとの詳細描画
    if mode == "front":
        # 正面：ラッチ（白い四角、黒フチ）
        draw.rectangle([7, 6, 8, 9], fill=LATCH_COLOR, outline=BLACK, width=1)
    elif mode == "top":
        # 上面：中央に小さなダイヤ型の模様
        draw.rectangle([6, 6, 9, 9], fill=DIAMOND_COLOR, outline=BLACK, width=1)
    elif mode == "side":
        # 側面/背面：何もしない（木とダイヤフチのみ）
        pass
    elif mode == "bottom":
        # 底面：ただの木のブロック（ダイヤフチなし）
        draw.rectangle([0, 0, 15, 15], fill=WOOD_COLOR, outline=WOOD_SHADOW, width=1)

    img.save(filename)
    print(f"✅ 生成しました: {filename}")

# テクスチャを4枚生成
generate_chest_texture("chest_front.png", mode="front")
generate_chest_texture("chest_side.png", mode="side")
generate_chest_texture("chest_top.png", mode="top")
generate_chest_texture("chest_bottom.png", mode="bottom")

print("\nすべて生成完了しました！")
print("これらを src/main/resources/assets/empc/textures/block/ に配置してください。")
package com.example.game.render

import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLUtils

class TextureManager(private val appContext: Context) {
    var jungleGround = 0; private set
    var sandBeach = 0; private set
    var cliffRock = 0; private set
    var concreteRust = 0; private set
    var woodPlank = 0; private set
    var rustedMetal = 0; private set
    var dinoHide = 0; private set
    var barkPalm = 0; private set
    var foliageFrond = 0; private set
    var humanSkin = 0; private set
    var gunFinish = 0; private set
    var raptorHide = 0; private set
    var tyrantHide = 0; private set
    var trikeHide = 0; private set
    var stegoHide = 0; private set
    var pineBough = 0; private set

    private val allTextures = IntArray(16)

    fun loadAll() {
        jungleGround = loadTexture("textures/tex_jungle_ground.png", 0)
        sandBeach = loadTexture("textures/tex_sand_beach.png", 1)
        cliffRock = loadTexture("textures/tex_cliff_rock.png", 2)
        concreteRust = loadTexture("textures/tex_concrete_rust.png", 3)
        woodPlank = loadTexture("textures/tex_wood_plank.png", 4)
        rustedMetal = loadTexture("textures/tex_rusted_metal.png", 5)
        dinoHide = loadTexture("textures/tex_dino_hide.png", 6)
        barkPalm = loadTexture("textures/tex_bark_palm.png", 7)
        foliageFrond = loadTexture("textures/tex_foliage_frond.png", 8)
        humanSkin = loadTexture("textures/tex_human_skin.png", 9)
        gunFinish = loadTexture("textures/tex_gun_finish.png", 10)
        raptorHide = loadTexture("textures/tex_raptor_jp.png", 11)
        tyrantHide = loadTexture("textures/tex_tyrant_jp.png", 12)
        trikeHide = loadTexture("textures/tex_trike_jp.png", 13)
        stegoHide = loadTexture("textures/tex_stego_jp.png", 14)
        pineBough = loadTexture("textures/tex_pine_bough.png", 15)
    }

    private fun loadTexture(assetPath: String, slot: Int): Int {
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        val id = texIds[0]
        if (id == 0) return 0

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_REPEAT)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)

        try {
            appContext.assets.open(assetPath).use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                    GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                    bmp.recycle()
                }
            }
        } catch (_: Throwable) {
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        allTextures[slot] = id
        return id
    }

    fun dispose() {
        GLES20.glDeleteTextures(allTextures.size, allTextures, 0)
    }
}

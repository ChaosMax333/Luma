package de.luma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import de.luma.quest.Rank
import kotlin.math.*

private val lavender = Color(0xFFCAB2FF)
private val ice = Color(0xFF80DEFF)
private val leaf = Color(0xFF68EFA6)
private val cream = Color(0xFFFFF4D6)

internal fun Rank.light() = when (this) {
    Rank.NOVICE -> Mint
    Rank.EXPLORER -> ice
    Rank.ADVENTURER -> leaf
    Rank.SCHOLAR -> lavender
    Rank.MASTER, Rank.LEGEND -> Sun
}

private fun DrawScope.star(at: Offset,r: Float,ink: Color,points: Int = 5) {
    drawPath(Path().apply {
        repeat(points * 2) { i ->
            val theta = PI * i / points - PI / 2
            val radius = if (i % 2 == 0) r else r * .38f
            val x = at.x + radius * cos(theta).toFloat()
            val y = at.y + radius * sin(theta).toFloat()
            if (i == 0) moveTo(x,y) else lineTo(x,y)
        }
        close()
    },ink)
}

private fun DrawScope.book(x: Float,y: Float,u: Float,open: Float) {
    for (side in listOf(-1f,1f)) {
        drawPath(Path().apply {
            moveTo(x,y+15*u)
            lineTo(x+side*23*u*open,y+9*u)
            lineTo(x+side*23*u*open,y-17*u)
            quadraticTo(x+side*10*u*open,y-17*u,x,y-10*u)
            close()
        },if (side > 0) cream else lavender)
        repeat(3) { line ->
            drawLine(Navy.copy(alpha = .46f),Offset(x+side*4*u*open,y+(-4+line*5)*u),
                Offset(x+side*17*u*open,y+(-7+line*5)*u),u)
        }
    }
}

// Read the single finite timeline during drawing. No per-particle Compose state or timers.
@Composable
internal fun CelebrationArt(rank: Rank,show: de.luma.quest.Show,modifier: Modifier,phase: () -> Float) {
    Canvas(modifier) {
        val t = phase()
        val u = min(size.width/300f,size.height/164f)
        val ink = rank.light()
        val second = if (rank == Rank.LEGEND) lavender else cream
        val enter = (t / .46f).coerceIn(0f,1f)
        val reveal = 1f-(1-enter).pow(3)
        val ease = if (show.quiet) 1f else reveal
        val glow = if (show.quiet) .28f else .24f + .18f * sin(t*PI).toFloat()
        val radius = 110*u
        drawCircle(Brush.radialGradient(listOf(ink.copy(alpha = glow),Color.Transparent),center,radius),radius)
        if (!show.reduced) {
            for (i in 0 until 36) {
                val angle = i * 2.4f + t * .32f
                val distance = (36 + (i*19 % 62) + 32*ease)*u
                val pos = center + Offset(cos(angle)*distance*1.16f,sin(angle)*distance*.76f)
                val color = (if (i % 3 == 0) second else ink).copy(alpha = .82f*(1-t*.65f))
                drawCircle(color.copy(alpha = .1f),5*u,pos)
                if (i%4 == 0) star(pos,4*u,color,4) else drawCircle(color,1.55f*u,pos)
            }
            repeat(18) { i ->
                val age = ((t-i%5*.055f)/.8f).coerceIn(0f,1f)
                val side = if (i%2 == 0) 1 else -1
                val p = center + Offset(side*(46+age*(47+i*11%60))*u,
                    (25-(215+i*17%98)*age+321*age*age)*u)
                rotate(36f*i+age*250,p) {
                    drawRoundRect((if (i%3 == 1) second else ink).copy(alpha = sin(PI*age).toFloat().coerceIn(0f,1f)*.7f),
                        p,Size(3*u,7*u),CornerRadius(u))
                }
            }
        }
        val lift = if (show.quiet) 0f else (1-ease)*24*u
        translate(center.x,center.y+lift) {
            scale(.68f+.32f*ease,pivot = Offset.Zero) {
                val c = Offset.Zero
                drawCircle(Navy,49*u,c)
                drawCircle(ink.copy(alpha = .32f),54*u,c,style = Stroke(u))
                drawCircle(ink,48*u,c,style = Stroke(2.2f*u))
                if (!show.rank && rank != Rank.NOVICE) {
                    rotate((1-ease)*-55,c) { star(c,33*u,ink) }
                    star(c,17*u,cream)
                } else when (rank) {
                    Rank.NOVICE -> {
                        drawCircle(Mint.copy(alpha = .14f*ease),42*u,c)
                        drawLine(ink,Offset(0f,23*u),Offset(0f,-9*u),4*u,StrokeCap.Round)
                        for (side in listOf(-1,1)) {
                            val y = if (side == 1) -5*u else 9*u
                            drawPath(Path().apply {
                                moveTo(0f,y)
                                quadraticTo(0f,y-22*u,side*23*u,y-22*u)
                                quadraticTo(side*23*u,y,0f,y)
                            },ink)
                        }
                    }
                    Rank.EXPLORER -> {
                        repeat(24) { i ->
                            rotate(i*15f,c) {
                                drawLine(ink,Offset(0f,-42*u),Offset(0f,if (i%6 == 0) -32*u else -38*u),2*u)
                            }
                        }
                        rotate(34f-(1-ease)*240,c) {
                            for (i in 0..1) rotate(i*180f,c) {
                                drawPath(Path().apply {
                                    moveTo(-8*u,0f); lineTo(0f,-34*u); lineTo(8*u,0f); close()
                                },if (i == 0) cream else ice)
                            }
                        }
                        drawCircle(Navy,4*u,c)
                    }
                    Rank.ADVENTURER -> {
                        repeat(2) { i ->
                            val r = (54+12*i+22*ease)*u
                            drawArc(leaf.copy(alpha = .58f),ease*125+i*180,115f,false,
                                Offset(-r,-r),Size(r*2,r*2),style = Stroke(2*u,cap = StrokeCap.Round))
                        }
                        scale(1f,ease.coerceAtLeast(.02f),pivot = Offset(0f,19*u)) {
                            drawPath(Path().apply {
                                moveTo(-35*u,19*u); lineTo(-10*u,-24*u); lineTo(5*u,2*u)
                                lineTo(16*u,-13*u); lineTo(34*u,19*u); close()
                            },leaf)
                            drawPath(Path().apply {
                                moveTo(-10*u,-24*u); lineTo(-10*u,19*u); lineTo(-35*u,19*u); close()
                            },Mint)
                            drawCircle(cream,5*u,Offset(16*u,-24*u))
                        }
                    }
                    Rank.SCHOLAR -> {
                        book(0f,6*u,1.23f*u,.18f+.82f*ease)
                        star(Offset(0f,-24*u),9*u,cream,4)
                        for (side in listOf(-1,1)) {
                            book(side*84*u,(18-29*ease)*u,.56f*u,ease)
                            star(Offset(side*64*u,27*u),6*u,lavender,4)
                        }
                    }
                    Rank.MASTER -> {
                        rotate((1-ease)*-32,c) {
                            for (side in listOf(-1,1)) drawLine(Sun,Offset(side*21*u,-31*u),
                                Offset(side*4*u,-3*u),11*u)
                            drawCircle(Sun,25*u,Offset(0f,9*u))
                            drawCircle(Navy,21*u,Offset(0f,9*u),style = Stroke(1.7f*u))
                            star(Offset(0f,9*u),15*u,Navy)
                        }
                    }
                    Rank.LEGEND -> {
                        repeat(2) { i ->
                            rotate(28f+i*125+(1-ease)*85,c) {
                                drawOval(if (i == 0) lavender else Sun,Offset(-85*u,-37*u),
                                    Size(170*u,74*u),style = Stroke(1.5f*u))
                            }
                        }
                        drawCircle(Color(0xFF472B78),42*u,c)
                        rotate((1-ease)*-145,c) {
                            star(c,36*u,Sun)
                            star(c,19*u,cream)
                        }
                        for (side in listOf(-1,1)) star(Offset(side*94*u,0f),11*u,lavender,4)
                    }
                }
            }
        }
    }
}

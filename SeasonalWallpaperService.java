package com.seasonal.wallpaper;

import android.graphics.*;
import android.service.wallpaper.WallpaperService;
import android.view.SurfaceHolder;

import java.util.Calendar;

public class SeasonalWallpaperService extends WallpaperService {

    @Override
    public Engine onCreateEngine() {
        return new SeasonalEngine();
    }

    class SeasonalEngine extends Engine {

        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean visible = true;
        private int width, height;

        // Animation tick (runs every frame)
        private final Runnable drawRunner = new Runnable() {
            @Override
            public void run() {
                draw();
                if (visible) {
                    getHandler().postDelayed(drawRunner, 33); // ~30fps
                }
            }
        };

        @Override
        public void onVisibilityChanged(boolean visible) {
            this.visible = visible;
            if (visible) {
                getHandler().post(drawRunner);
            } else {
                getHandler().removeCallbacks(drawRunner);
            }
        }

        @Override
        public void onSurfaceChanged(SurfaceHolder holder, int format, int width, int height) {
            this.width = width;
            this.height = height;
        }

        @Override
        public void onSurfaceDestroyed(SurfaceHolder holder) {
            visible = false;
            getHandler().removeCallbacks(drawRunner);
        }

        // ─────────────────────────────────────────────
        //  MAIN DRAW
        // ─────────────────────────────────────────────
        private void draw() {
            SurfaceHolder holder = getSurfaceHolder();
            Canvas canvas = null;
            try {
                canvas = holder.lockCanvas();
                if (canvas == null) return;

                Calendar cal = Calendar.getInstance();
                int hour   = cal.get(Calendar.HOUR_OF_DAY);
                int minute = cal.get(Calendar.MINUTE);
                int month  = cal.get(Calendar.MONTH); // 0-11
                float timeOfDay = hour + minute / 60f; // 0..24

                Season season = getSeason(month);
                float dayProgress = timeOfDay / 24f; // 0..1

                drawSky(canvas, timeOfDay, season);
                drawCelestialBodies(canvas, timeOfDay, season);
                drawStars(canvas, timeOfDay);
                drawMountain(canvas, season);
                drawGround(canvas, season);
                drawTree(canvas, season);
                drawWeatherParticles(canvas, season, timeOfDay);
                drawSeasonLabel(canvas, season, timeOfDay);

            } finally {
                if (canvas != null) holder.unlockCanvasAndPost(canvas);
            }
        }

        // ─────────────────────────────────────────────
        //  SEASON
        // ─────────────────────────────────────────────
        enum Season { SPRING, SUMMER, AUTUMN, WINTER }

        Season getSeason(int month) {
            if (month >= 2 && month <= 4) return Season.SPRING;
            if (month >= 5 && month <= 7) return Season.SUMMER;
            if (month >= 8 && month <= 10) return Season.AUTUMN;
            return Season.WINTER;
        }

        // ─────────────────────────────────────────────
        //  SKY GRADIENT  (changes smoothly by time)
        // ─────────────────────────────────────────────
        void drawSky(Canvas canvas, float hour, Season season) {
            // Key sky colors at different times
            int[] skyTop    = getSkyTopColor(hour, season);
            int[] skyBottom = getSkyBottomColor(hour, season);

            LinearGradient gradient = new LinearGradient(
                    0, 0, 0, height * 0.72f,
                    Color.rgb(skyTop[0], skyTop[1], skyTop[2]),
                    Color.rgb(skyBottom[0], skyBottom[1], skyBottom[2]),
                    Shader.TileMode.CLAMP
            );
            paint.setShader(gradient);
            canvas.drawRect(0, 0, width, height, paint);
            paint.setShader(null);

            // Horizon glow at sunrise/sunset
            if ((hour >= 5f && hour <= 8f) || (hour >= 17f && hour <= 20f)) {
                float intensity = (hour >= 5f && hour <= 8f)
                        ? 1f - Math.abs(hour - 6.5f) / 1.5f
                        : 1f - Math.abs(hour - 18.5f) / 1.5f;
                intensity = Math.max(0, intensity);
                int glowAlpha = (int)(180 * intensity);
                RadialGradient glow = new RadialGradient(
                        width / 2f, height * 0.55f,
                        width * 0.7f,
                        Color.argb(glowAlpha, 255, 140, 50),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                );
                paint.setShader(glow);
                canvas.drawRect(0, 0, width, height, paint);
                paint.setShader(null);
            }
        }

        int[] getSkyTopColor(float hour, Season season) {
            // Night: deep navy/purple, Dawn: deep orange-blue, Day: blue, Dusk: orange
            if (hour < 5f || hour >= 22f)  return new int[]{10, 10, 40};
            if (hour < 6f)                  return lerp3(new int[]{10,10,40}, new int[]{80,40,80}, (hour-5f));
            if (hour < 7f)                  return lerp3(new int[]{80,40,80}, new int[]{30,100,180}, (hour-6f));
            if (hour < 18f) {
                // daytime — season tint
                if (season == Season.SUMMER) return new int[]{30, 130, 220};
                if (season == Season.SPRING) return new int[]{60, 150, 210};
                if (season == Season.AUTUMN) return new int[]{60, 110, 190};
                return new int[]{80, 110, 180}; // winter
            }
            if (hour < 19f) return lerp3(new int[]{30,100,180}, new int[]{200,80,30}, (hour-18f));
            if (hour < 20f) return lerp3(new int[]{200,80,30}, new int[]{80,30,80}, (hour-19f));
            if (hour < 21f) return lerp3(new int[]{80,30,80}, new int[]{20,10,50}, (hour-20f));
            return new int[]{10, 10, 40};
        }

        int[] getSkyBottomColor(float hour, Season season) {
            if (hour < 5f || hour >= 22f)  return new int[]{5, 5, 25};
            if (hour < 6f)                  return new int[]{100, 50, 60};
            if (hour < 7f)                  return new int[]{200, 130, 80};
            if (hour < 18f) {
                if (season == Season.SUMMER) return new int[]{120, 190, 240};
                if (season == Season.SPRING) return new int[]{140, 200, 230};
                if (season == Season.AUTUMN) return new int[]{150, 170, 200};
                return new int[]{170, 185, 210};
            }
            if (hour < 19f) return new int[]{240, 130, 60};
            if (hour < 20f) return new int[]{160, 60, 60};
            return new int[]{30, 15, 40};
        }

        int[] lerp3(int[] a, int[] b, float t) {
            t = Math.max(0, Math.min(1, t));
            return new int[]{
                    (int)(a[0] + (b[0]-a[0])*t),
                    (int)(a[1] + (b[1]-a[1])*t),
                    (int)(a[2] + (b[2]-a[2])*t)
            };
        }

        // ─────────────────────────────────────────────
        //  STARS
        // ─────────────────────────────────────────────
        final float[] starX = new float[80];
        final float[] starY = new float[80];
        boolean starsInit = false;

        void drawStars(Canvas canvas, float hour) {
            float alpha = 0f;
            if (hour < 5f)   alpha = 1f;
            else if (hour < 6f) alpha = 1f - (hour - 5f);
            else if (hour >= 20f && hour < 21f) alpha = (hour - 20f);
            else if (hour >= 21f) alpha = 1f;

            if (alpha <= 0) return;

            if (!starsInit) {
                java.util.Random rng = new java.util.Random(42);
                for (int i = 0; i < starX.length; i++) {
                    starX[i] = rng.nextFloat();
                    starY[i] = rng.nextFloat() * 0.5f;
                }
                starsInit = true;
            }

            paint.setColor(Color.argb((int)(255 * alpha), 255, 255, 255));
            for (int i = 0; i < starX.length; i++) {
                float r = (i % 3 == 0) ? 2.5f : 1.5f;
                canvas.drawCircle(starX[i] * width, starY[i] * height * 0.7f, r, paint);
            }
        }

        // ─────────────────────────────────────────────
        //  SUN & MOON
        //  Sun rises at 6am (east/left), sets at 18pm (west/right)
        //  Moon rises at 20pm, sets at 5am
        // ─────────────────────────────────────────────
        void drawCelestialBodies(Canvas canvas, float hour, Season season) {
            float horizonY = height * 0.55f;
            float arcHeight = height * 0.55f; // how high they go

            // --- SUN ---
            // Visible 5am to 19pm, peak at noon
            if (hour >= 5f && hour <= 19f) {
                float t = (hour - 5f) / 14f; // 0 at 5am, 1 at 7pm
                float sunX = width * (0.05f + t * 0.90f);
                // Parabolic arc: highest at noon (t=0.5)
                float sunY = horizonY - arcHeight * 4f * t * (1f - t);
                float alpha = 1f;
                if (hour < 6f) alpha = hour - 5f;
                else if (hour > 18f) alpha = 19f - hour;
                alpha = Math.max(0, Math.min(1, alpha));

                // Sun glow
                RadialGradient sunGlow = new RadialGradient(sunX, sunY, 90,
                        Color.argb((int)(120*alpha), 255, 220, 80),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP);
                paint.setShader(sunGlow);
                canvas.drawCircle(sunX, sunY, 90, paint);
                paint.setShader(null);

                // Sun body — summer = bright yellow, winter = pale
                int sunR = 255, sunG = season == Season.WINTER ? 220 : 240, sunB = season == Season.WINTER ? 180 : 80;
                paint.setColor(Color.argb((int)(255*alpha), sunR, sunG, sunB));
                canvas.drawCircle(sunX, sunY, 36, paint);
            }

            // --- MOON ---
            // Visible 19pm to 6am
            boolean moonVisible = hour >= 19f || hour < 6f;
            if (moonVisible) {
                float t;
                if (hour >= 19f) t = (hour - 19f) / 11f;        // 0 at 7pm
                else             t = (hour + 5f) / 11f;           // continues past midnight
                t = Math.min(t, 1f);
                float moonX = width * (0.05f + t * 0.90f);
                float moonY = horizonY - arcHeight * 3.5f * t * (1f - t);
                float alpha = 1f;
                if (hour >= 19f && hour < 20f) alpha = hour - 19f;
                else if (hour >= 5f && hour < 6f) alpha = 6f - hour;
                alpha = Math.max(0, Math.min(1, alpha));

                // Moon glow
                RadialGradient moonGlow = new RadialGradient(moonX, moonY, 70,
                        Color.argb((int)(80*alpha), 200, 210, 255),
                        Color.TRANSPARENT, Shader.TileMode.CLAMP);
                paint.setShader(moonGlow);
                canvas.drawCircle(moonX, moonY, 70, paint);
                paint.setShader(null);

                // Moon body
                paint.setColor(Color.argb((int)(255*alpha), 230, 235, 255));
                canvas.drawCircle(moonX, moonY, 28, paint);

                // Crescent shadow
                paint.setColor(Color.argb((int)(200*alpha), 100, 110, 160));
                canvas.drawCircle(moonX + 10, moonY - 5, 24, paint);
            }
        }

        // ─────────────────────────────────────────────
        //  MOUNTAIN
        // ─────────────────────────────────────────────
        void drawMountain(Canvas canvas, Season season) {
            float baseY = height * 0.72f;

            // Far mountain (lighter)
            Path farMtn = new Path();
            farMtn.moveTo(0, baseY);
            farMtn.lineTo(width * 0.15f, baseY * 0.38f);
            farMtn.lineTo(width * 0.38f, baseY * 0.60f);
            farMtn.lineTo(width * 0.55f, baseY * 0.30f);
            farMtn.lineTo(width * 0.75f, baseY * 0.55f);
            farMtn.lineTo(width, baseY * 0.42f);
            farMtn.lineTo(width, baseY);
            farMtn.close();

            int[] mtnColor = getMountainColor(season, true);
            paint.setColor(Color.rgb(mtnColor[0], mtnColor[1], mtnColor[2]));
            canvas.drawPath(farMtn, paint);

            // Near mountain (darker)
            Path nearMtn = new Path();
            nearMtn.moveTo(0, baseY);
            nearMtn.lineTo(width * 0.10f, baseY * 0.52f);
            nearMtn.lineTo(width * 0.30f, baseY * 0.72f);
            nearMtn.lineTo(width * 0.45f, baseY * 0.42f);
            nearMtn.lineTo(width * 0.60f, baseY * 0.68f);
            nearMtn.lineTo(width * 0.78f, baseY * 0.48f);
            nearMtn.lineTo(width, baseY * 0.65f);
            nearMtn.lineTo(width, baseY);
            nearMtn.close();

            int[] mtnColor2 = getMountainColor(season, false);
            paint.setColor(Color.rgb(mtnColor2[0], mtnColor2[1], mtnColor2[2]));
            canvas.drawPath(nearMtn, paint);

            // Snow caps on peaks (winter and high peaks always)
            if (season == Season.WINTER || season == Season.AUTUMN) {
                drawSnowCap(canvas, width * 0.55f, baseY * 0.30f, 60f);
                drawSnowCap(canvas, width * 0.78f, baseY * 0.48f, 45f);
                drawSnowCap(canvas, width * 0.45f, baseY * 0.42f, 40f);
            }
            if (season == Season.WINTER) {
                drawSnowCap(canvas, width * 0.15f, baseY * 0.38f, 50f);
                drawSnowCap(canvas, width * 0.10f, baseY * 0.52f, 35f);
            }
        }

        void drawSnowCap(Canvas canvas, float peakX, float peakY, float size) {
            Path cap = new Path();
            cap.moveTo(peakX, peakY);
            cap.lineTo(peakX - size, peakY + size * 0.7f);
            cap.lineTo(peakX + size, peakY + size * 0.7f);
            cap.close();
            paint.setColor(Color.argb(220, 240, 245, 255));
            canvas.drawPath(cap, paint);
        }

        int[] getMountainColor(Season season, boolean far) {
            switch (season) {
                case SPRING: return far ? new int[]{100,130,110} : new int[]{70,100,80};
                case SUMMER: return far ? new int[]{80,120,90}  : new int[]{50,90,60};
                case AUTUMN: return far ? new int[]{120,100,70} : new int[]{90,70,50};
                case WINTER: return far ? new int[]{130,140,160}: new int[]{90,100,120};
                default:     return new int[]{80,100,80};
            }
        }

        // ─────────────────────────────────────────────
        //  GROUND
        // ─────────────────────────────────────────────
        void drawGround(Canvas canvas, Season season) {
            float baseY = height * 0.72f;

            int[] g1 = getGroundColor(season);
            LinearGradient groundGrad = new LinearGradient(
                    0, baseY, 0, height,
                    Color.rgb(g1[0], g1[1], g1[2]),
                    Color.rgb(g1[0]/2, g1[1]/2, g1[2]/2),
                    Shader.TileMode.CLAMP
            );
            paint.setShader(groundGrad);
            canvas.drawRect(0, baseY, width, height, paint);
            paint.setShader(null);

            // Snow overlay in winter
            if (season == Season.WINTER) {
                paint.setColor(Color.argb(200, 230, 238, 255));
                canvas.drawRect(0, baseY + 10, width, height, paint);
                // Snow bumps
                paint.setColor(Color.argb(220, 240, 248, 255));
                for (int i = 0; i < 6; i++) {
                    float bx = width * (i / 6f + 0.08f);
                    canvas.drawOval(bx - 80, baseY - 8, bx + 80, baseY + 30, paint);
                }
            }

            // Fallen leaves in autumn
            if (season == Season.AUTUMN) {
                int[] leafColors = {
                        Color.rgb(200,80,30), Color.rgb(220,130,20),
                        Color.rgb(180,60,20), Color.rgb(240,160,40)
                };
                java.util.Random rng = new java.util.Random(77);
                for (int i = 0; i < 30; i++) {
                    float lx = rng.nextFloat() * width;
                    float ly = baseY + rng.nextFloat() * (height - baseY) * 0.4f;
                    paint.setColor(leafColors[i % leafColors.length]);
                    canvas.drawOval(lx - 7, ly - 4, lx + 7, ly + 4, paint);
                }
            }
        }

        int[] getGroundColor(Season season) {
            switch (season) {
                case SPRING: return new int[]{80, 160, 80};
                case SUMMER: return new int[]{60, 140, 50};
                case AUTUMN: return new int[]{120, 90, 40};
                case WINTER: return new int[]{180, 200, 220};
                default:     return new int[]{80, 140, 70};
            }
        }

        // ─────────────────────────────────────────────
        //  TREE  (left side, changes per season)
        // ─────────────────────────────────────────────
        void drawTree(Canvas canvas, Season season) {
            float baseY = height * 0.72f;
            float trunkX = width * 0.20f;
            float trunkBottom = baseY;
            float trunkTop = baseY - height * 0.18f;
            float trunkW = width * 0.018f;

            // Trunk
            paint.setColor(Color.rgb(80, 55, 35));
            canvas.drawRoundRect(
                    trunkX - trunkW, trunkTop,
                    trunkX + trunkW, trunkBottom,
                    6, 6, paint
            );

            // Branches
            drawBranch(canvas, trunkX, trunkTop + (trunkBottom - trunkTop) * 0.3f,
                    -40f, height * 0.06f);
            drawBranch(canvas, trunkX, trunkTop + (trunkBottom - trunkTop) * 0.55f,
                    35f, height * 0.055f);
            drawBranch(canvas, trunkX, trunkTop + (trunkBottom - trunkTop) * 0.70f,
                    -30f, height * 0.045f);

            // Foliage / canopy by season
            switch (season) {
                case SPRING: drawSpringCanopy(canvas, trunkX, trunkTop); break;
                case SUMMER: drawSummerCanopy(canvas, trunkX, trunkTop); break;
                case AUTUMN: drawAutumnCanopy(canvas, trunkX, trunkTop); break;
                case WINTER: drawWinterCanopy(canvas, trunkX, trunkTop); break;
            }
        }

        void drawBranch(Canvas canvas, float x, float y, float angleDeg, float len) {
            double rad = Math.toRadians(angleDeg - 90);
            float ex = x + (float)(Math.cos(rad) * len);
            float ey = y + (float)(Math.sin(rad) * len);
            paint.setColor(Color.rgb(80, 55, 35));
            paint.setStrokeWidth(5f);
            paint.setStyle(Paint.Style.STROKE);
            canvas.drawLine(x, y, ex, ey, paint);
            paint.setStyle(Paint.Style.FILL);
        }

        void drawSpringCanopy(Canvas canvas, float cx, float topY) {
            // Light green with pink blossom hints
            float r = width * 0.13f;
            paint.setColor(Color.argb(220, 100, 180, 80));
            canvas.drawCircle(cx, topY + r * 0.2f, r, paint);
            canvas.drawCircle(cx - r * 0.6f, topY + r * 0.5f, r * 0.75f, paint);
            canvas.drawCircle(cx + r * 0.6f, topY + r * 0.5f, r * 0.75f, paint);
            // Blossoms
            paint.setColor(Color.argb(180, 255, 180, 200));
            java.util.Random rng = new java.util.Random(11);
            for (int i = 0; i < 20; i++) {
                float bx = cx + (rng.nextFloat() - 0.5f) * r * 2f;
                float by = topY + (rng.nextFloat()) * r * 1.5f;
                canvas.drawCircle(bx, by, 6 + rng.nextFloat() * 5f, paint);
            }
        }

        void drawSummerCanopy(Canvas canvas, float cx, float topY) {
            float r = width * 0.15f;
            paint.setColor(Color.argb(240, 40, 130, 40));
            canvas.drawCircle(cx, topY + r * 0.15f, r, paint);
            paint.setColor(Color.argb(200, 30, 110, 30));
            canvas.drawCircle(cx - r * 0.55f, topY + r * 0.45f, r * 0.80f, paint);
            canvas.drawCircle(cx + r * 0.55f, topY + r * 0.45f, r * 0.80f, paint);
            // Highlight
            paint.setColor(Color.argb(80, 80, 200, 80));
            canvas.drawCircle(cx - r * 0.2f, topY - r * 0.1f, r * 0.5f, paint);
        }

        void drawAutumnCanopy(Canvas canvas, float cx, float topY) {
            float r = width * 0.13f;
            int[] colors = {
                    Color.argb(220, 200, 80, 20),
                    Color.argb(200, 220, 130, 20),
                    Color.argb(210, 180, 60, 10)
            };
            float[] offX = {0f, -r*0.6f, r*0.6f};
            float[] offY = {r*0.15f, r*0.5f, r*0.5f};
            float[] radii = {r, r*0.75f, r*0.75f};
            for (int i = 0; i < 3; i++) {
                paint.setColor(colors[i]);
                canvas.drawCircle(cx + offX[i], topY + offY[i], radii[i], paint);
            }
            // Falling leaves
            java.util.Random rng = new java.util.Random((int)(System.currentTimeMillis()/500));
            int[] leafC = {Color.rgb(210,80,20), Color.rgb(230,140,20), Color.rgb(190,60,10)};
            for (int i = 0; i < 8; i++) {
                float lx = cx + (rng.nextFloat()-0.5f)*r*3f;
                float ly = topY + r + rng.nextFloat()*height*0.12f;
                paint.setColor(leafC[i%3]);
                canvas.drawOval(lx-9, ly-5, lx+9, ly+5, paint);
            }
        }

        void drawWinterCanopy(Canvas canvas, float cx, float topY) {
            // Bare branches with snow
            paint.setColor(Color.rgb(80, 55, 35));
            paint.setStrokeWidth(4f);
            paint.setStyle(Paint.Style.STROKE);
            float r = width * 0.12f;
            // Extra bare branches
            for (int i = 0; i < 6; i++) {
                double angle = Math.toRadians(-120 + i * 40);
                float ex = cx + (float)(Math.cos(angle) * r);
                float ey = topY + (float)(Math.sin(angle) * r);
                canvas.drawLine(cx, topY + r*0.3f, ex, ey, paint);
                // Sub-branch
                double a2 = angle - 0.4;
                canvas.drawLine(ex, ey,
                        ex + (float)(Math.cos(a2)*r*0.4f),
                        ey + (float)(Math.sin(a2)*r*0.4f), paint);
            }
            paint.setStyle(Paint.Style.FILL);
            // Snow on branches
            paint.setColor(Color.argb(200, 230, 240, 255));
            for (int i = 0; i < 6; i++) {
                double angle = Math.toRadians(-120 + i * 40);
                float ex = cx + (float)(Math.cos(angle) * r * 0.6f);
                float ey = topY + (float)(Math.sin(angle) * r * 0.6f);
                canvas.drawCircle(ex, ey, 8f, paint);
            }
        }

        // ─────────────────────────────────────────────
        //  WEATHER PARTICLES
        // ─────────────────────────────────────────────
        float[] particleX = new float[60];
        float[] particleY = new float[60];
        float[] particleSpeed = new float[60];
        boolean particlesInit = false;

        void drawWeatherParticles(Canvas canvas, Season season, float hour) {
            if (season == Season.SPRING || season == Season.WINTER) {
                if (!particlesInit) {
                    java.util.Random rng = new java.util.Random();
                    for (int i = 0; i < particleX.length; i++) {
                        particleX[i] = rng.nextFloat() * width;
                        particleY[i] = rng.nextFloat() * height;
                        particleSpeed[i] = 2f + rng.nextFloat() * 4f;
                    }
                    particlesInit = true;
                }
                for (int i = 0; i < particleX.length; i++) {
                    particleY[i] += particleSpeed[i];
                    particleX[i] += (season == Season.WINTER) ? 1.5f : 0.5f;
                    if (particleY[i] > height) { particleY[i] = 0; particleX[i] = (float)(Math.random()*width); }
                    if (particleX[i] > width)  { particleX[i] = 0; }

                    if (season == Season.WINTER) {
                        // Snowflake
                        paint.setColor(Color.argb(200, 220, 235, 255));
                        canvas.drawCircle(particleX[i], particleY[i], 4f, paint);
                        paint.setColor(Color.argb(100, 255,255,255));
                        canvas.drawCircle(particleX[i], particleY[i], 7f, paint);
                    } else {
                        // Petal — spring
                        paint.setColor(Color.argb(160, 255, 180, 200));
                        canvas.drawOval(particleX[i]-6, particleY[i]-3,
                                        particleX[i]+6, particleY[i]+3, paint);
                    }
                }
            }
        }

        // ─────────────────────────────────────────────
        //  SEASON + TIME LABEL  (subtle, bottom corner)
        // ─────────────────────────────────────────────
        void drawSeasonLabel(Canvas canvas, Season season, float hour) {
            String[] names = {"Spring", "Summer", "Autumn", "Winter"};
            String seasonName = names[season.ordinal()];

            int h = (int) hour;
            int m = (int)((hour - h) * 60);
            String timeStr = String.format("%02d:%02d", h, m);

            paint.setTextSize(38f);
            paint.setColor(Color.argb(120, 255, 255, 255));
            paint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
            canvas.drawText(seasonName + "  " + timeStr, 60, height - 80, paint);
        }
    }
}

/*
 * Copyright 2026 Naofumi Fukue
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.naofum.mermaid4j.internal.geom;

import java.util.ArrayList;
import java.util.List;

/**
 * パスのサンプリング、接線、端点の短縮。
 */
public final class PathUtils {

    private PathUtils() {
    }

    /** パスを折れ線に近似してサンプリングする（始点・終点を含む）。 */
    public static List<Pt> flatten(Path path, int curveSamples) {
        List<Pt> pts = new ArrayList<>();
        double cx = 0;
        double cy = 0;
        double startX = 0;
        double startY = 0;
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                cx = m.x();
                cy = m.y();
                startX = cx;
                startY = cy;
                addPoint(pts, new Pt(cx, cy));
            } else if (s instanceof Path.LineTo l) {
                cx = l.x();
                cy = l.y();
                addPoint(pts, new Pt(cx, cy));
            } else if (s instanceof Path.QuadTo q) {
                double x0 = cx;
                double y0 = cy;
                for (int i = 1; i <= curveSamples; i++) {
                    double t = (double) i / curveSamples;
                    double mt = 1.0 - t;
                    double x = mt * mt * x0 + 2 * mt * t * q.cx() + t * t * q.x();
                    double y = mt * mt * y0 + 2 * mt * t * q.cy() + t * t * q.y();
                    addPoint(pts, new Pt(x, y));
                }
                cx = q.x();
                cy = q.y();
            } else if (s instanceof Path.CubicTo c) {
                double x0 = cx;
                double y0 = cy;
                for (int i = 1; i <= curveSamples; i++) {
                    double t = (double) i / curveSamples;
                    double mt = 1.0 - t;
                    double x = mt * mt * mt * x0 + 3 * mt * mt * t * c.c1x() + 3 * mt * t * t * c.c2x() + t * t * t * c.x();
                    double y = mt * mt * mt * y0 + 3 * mt * mt * t * c.c1y() + 3 * mt * t * t * c.c2y() + t * t * t * c.y();
                    addPoint(pts, new Pt(x, y));
                }
                cx = c.x();
                cy = c.y();
            } else if (s instanceof Path.Close) {
                cx = startX;
                cy = startY;
                addPoint(pts, new Pt(cx, cy));
            }
        }
        return pts;
    }

    private static void addPoint(List<Pt> pts, Pt p) {
        if (!pts.isEmpty()) {
            Pt last = pts.get(pts.size() - 1);
            if (Math.abs(last.x() - p.x()) < 1e-9 && Math.abs(last.y() - p.y()) < 1e-9) {
                return;
            }
        }
        pts.add(p);
    }

    /** 折れ線上の割合（0〜1、弧長基準）の点。 */
    public static Pt pointAtFraction(List<Pt> pts, double fraction) {
        if (pts.isEmpty()) {
            return new Pt(0, 0);
        }
        if (pts.size() == 1) {
            return pts.get(0);
        }
        double total = 0;
        double[] lengths = new double[pts.size() - 1];
        for (int i = 0; i < pts.size() - 1; i++) {
            lengths[i] = pts.get(i).distanceTo(pts.get(i + 1));
            total += lengths[i];
        }
        if (total <= 1e-9) {
            return pts.get(0);
        }
        double target = Math.max(0.0, Math.min(1.0, fraction)) * total;
        double acc = 0;
        for (int i = 0; i < lengths.length; i++) {
            if (acc + lengths[i] >= target || i == lengths.length - 1) {
                double t = lengths[i] <= 1e-9 ? 0 : (target - acc) / lengths[i];
                t = Math.max(0.0, Math.min(1.0, t));
                Pt a = pts.get(i);
                Pt b = pts.get(i + 1);
                return new Pt(a.x() + (b.x() - a.x()) * t, a.y() + (b.y() - a.y()) * t);
            }
            acc += lengths[i];
        }
        return pts.get(pts.size() - 1);
    }

    public static Pt pointAtFraction(Path path, double fraction) {
        return pointAtFraction(flatten(path, 12), fraction);
    }

    /** 始点における進行方向の単位ベクトル。 */
    public static double[] tangentAtStart(Path path) {
        List<Path.Segment> segs = path.segments();
        double sx = 0;
        double sy = 0;
        boolean haveMove = false;
        for (Path.Segment s : segs) {
            if (s instanceof Path.MoveTo m) {
                sx = m.x();
                sy = m.y();
                haveMove = true;
                continue;
            }
            if (!haveMove) {
                continue;
            }
            double dx = 0;
            double dy = 0;
            if (s instanceof Path.LineTo l) {
                dx = l.x() - sx;
                dy = l.y() - sy;
            } else if (s instanceof Path.QuadTo q) {
                dx = q.cx() - sx;
                dy = q.cy() - sy;
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = q.x() - sx;
                    dy = q.y() - sy;
                }
            } else if (s instanceof Path.CubicTo c) {
                dx = c.c1x() - sx;
                dy = c.c1y() - sy;
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = c.c2x() - sx;
                    dy = c.c2y() - sy;
                }
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = c.x() - sx;
                    dy = c.y() - sy;
                }
            } else if (s instanceof Path.Close) {
                break;
            }
            if (Math.abs(dx) > 1e-9 || Math.abs(dy) > 1e-9) {
                return normalize(dx, dy);
            }
            // 長さ 0 のセグメントは読み飛ばして次のセグメントの始点を使う
            if (s instanceof Path.LineTo l) {
                sx = l.x();
                sy = l.y();
            } else if (s instanceof Path.QuadTo q) {
                sx = q.x();
                sy = q.y();
            } else if (s instanceof Path.CubicTo c) {
                sx = c.x();
                sy = c.y();
            }
        }
        return new double[] {0, 1};
    }

    /** 終点に到着する進行方向の単位ベクトル。 */
    public static double[] tangentAtEnd(Path path) {
        double cx = 0;
        double cy = 0;
        double[] result = null;
        double startX = 0;
        double startY = 0;
        for (Path.Segment s : path.segments()) {
            if (s instanceof Path.MoveTo m) {
                cx = m.x();
                cy = m.y();
                startX = cx;
                startY = cy;
            } else if (s instanceof Path.LineTo l) {
                double dx = l.x() - cx;
                double dy = l.y() - cy;
                if (Math.abs(dx) > 1e-9 || Math.abs(dy) > 1e-9) {
                    result = normalize(dx, dy);
                }
                cx = l.x();
                cy = l.y();
            } else if (s instanceof Path.QuadTo q) {
                double dx = q.x() - q.cx();
                double dy = q.y() - q.cy();
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = q.x() - cx;
                    dy = q.y() - cy;
                }
                if (Math.abs(dx) > 1e-9 || Math.abs(dy) > 1e-9) {
                    result = normalize(dx, dy);
                }
                cx = q.x();
                cy = q.y();
            } else if (s instanceof Path.CubicTo c) {
                double dx = c.x() - c.c2x();
                double dy = c.y() - c.c2y();
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = c.c2x() - c.c1x();
                    dy = c.c2y() - c.c1y();
                }
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = c.x() - cx;
                    dy = c.y() - cy;
                }
                if (Math.abs(dx) > 1e-9 || Math.abs(dy) > 1e-9) {
                    result = normalize(dx, dy);
                }
                cx = c.x();
                cy = c.y();
            } else if (s instanceof Path.Close) {
                cx = startX;
                cy = startY;
            }
        }
        return result == null ? new double[] {0, 1} : result;
    }

    /** 終点側を進行方向と逆向きに distance だけ縮める。 */
    public static Path trimEnd(Path path, double distance) {
        if (distance <= 0 || path.segments().isEmpty()) {
            return path;
        }
        List<Path.Segment> segs = new ArrayList<>(path.segments());
        for (int i = segs.size() - 1; i >= 0; i--) {
            Path.Segment s = segs.get(i);
            if (s instanceof Path.Close || s instanceof Path.MoveTo) {
                continue;
            }
            if (s instanceof Path.LineTo l) {
                Pt prev = endpointBefore(segs, i);
                double dx = l.x() - prev.x();
                double dy = l.y() - prev.y();
                double len = Math.hypot(dx, dy);
                if (len < 1e-9) {
                    continue;
                }
                double d = Math.min(distance, len * 0.8);
                segs.set(i, new Path.LineTo(l.x() - dx / len * d, l.y() - dy / len * d));
                return rebuild(segs);
            }
            if (s instanceof Path.CubicTo c) {
                double[] t = tangentAtEnd(path);
                Pt prev = endpointBefore(segs, i);
                double dx = c.x() - c.c2x();
                double dy = c.y() - c.c2y();
                if (Math.abs(dx) < 1e-9 && Math.abs(dy) < 1e-9) {
                    dx = t[0];
                    dy = t[1];
                } else {
                    double len = Math.hypot(dx, dy);
                    dx /= len;
                    dy /= len;
                }
                segs.set(i, new Path.CubicTo(c.c1x(), c.c1y(), c.c2x() - dx * distance, c.c2y() - dy * distance,
                        c.x() - dx * distance, c.y() - dy * distance));
                return rebuild(segs);
            }
            if (s instanceof Path.QuadTo q) {
                double dx = q.x() - q.cx();
                double dy = q.y() - q.cy();
                double len = Math.hypot(dx, dy);
                if (len < 1e-9) {
                    continue;
                }
                double d = Math.min(distance, len * 0.8);
                segs.set(i, new Path.QuadTo(q.cx() - dx / len * d, q.cy() - dy / len * d,
                        q.x() - dx / len * d, q.y() - dy / len * d));
                return rebuild(segs);
            }
        }
        return path;
    }

    /** 始点側を進行方向に distance だけ縮める。 */
    public static Path trimStart(Path path, double distance) {
        if (distance <= 0 || path.segments().isEmpty()) {
            return path;
        }
        List<Path.Segment> segs = new ArrayList<>(path.segments());
        int moveIdx = -1;
        for (int i = 0; i < segs.size(); i++) {
            if (segs.get(i) instanceof Path.MoveTo) {
                moveIdx = i;
                break;
            }
        }
        if (moveIdx < 0) {
            return path;
        }
        Path.MoveTo move = (Path.MoveTo) segs.get(moveIdx);
        for (int i = moveIdx + 1; i < segs.size(); i++) {
            Path.Segment s = segs.get(i);
            double[] t = tangentAtStart(path);
            if (s instanceof Path.LineTo l) {
                double dx = l.x() - move.x();
                double dy = l.y() - move.y();
                double len = Math.hypot(dx, dy);
                if (len < 1e-9) {
                    continue;
                }
                double d = Math.min(distance, len * 0.8);
                segs.set(moveIdx, new Path.MoveTo(move.x() + dx / len * d, move.y() + dy / len * d));
                return rebuild(segs);
            }
            if (s instanceof Path.CubicTo c) {
                segs.set(moveIdx, new Path.MoveTo(move.x() + t[0] * distance, move.y() + t[1] * distance));
                segs.set(i, new Path.CubicTo(c.c1x() + t[0] * distance, c.c1y() + t[1] * distance,
                        c.c2x(), c.c2y(), c.x(), c.y()));
                return rebuild(segs);
            }
            if (s instanceof Path.QuadTo q) {
                segs.set(moveIdx, new Path.MoveTo(move.x() + t[0] * distance, move.y() + t[1] * distance));
                segs.set(i, new Path.QuadTo(q.cx() + t[0] * distance, q.cy() + t[1] * distance, q.x(), q.y()));
                return rebuild(segs);
            }
        }
        return path;
    }

    private static Pt endpointBefore(List<Path.Segment> segs, int index) {
        for (int i = index - 1; i >= 0; i--) {
            Path.Segment s = segs.get(i);
            if (s instanceof Path.LineTo l) {
                return new Pt(l.x(), l.y());
            }
            if (s instanceof Path.QuadTo q) {
                return new Pt(q.x(), q.y());
            }
            if (s instanceof Path.CubicTo c) {
                return new Pt(c.x(), c.y());
            }
            if (s instanceof Path.MoveTo m) {
                return new Pt(m.x(), m.y());
            }
        }
        return new Pt(0, 0);
    }

    private static Path rebuild(List<Path.Segment> segs) {
        Path.Builder b = Path.builder();
        for (Path.Segment s : segs) {
            if (s instanceof Path.MoveTo m) {
                b.moveTo(m.x(), m.y());
            } else if (s instanceof Path.LineTo l) {
                b.lineTo(l.x(), l.y());
            } else if (s instanceof Path.QuadTo q) {
                b.quadTo(q.cx(), q.cy(), q.x(), q.y());
            } else if (s instanceof Path.CubicTo c) {
                b.cubicTo(c.c1x(), c.c1y(), c.c2x(), c.c2y(), c.x(), c.y());
            } else if (s instanceof Path.Close) {
                b.close();
            }
        }
        return b.build();
    }

    private static double[] normalize(double dx, double dy) {
        double len = Math.hypot(dx, dy);
        if (len < 1e-12) {
            return new double[] {0, 1};
        }
        return new double[] {dx / len, dy / len};
    }
}

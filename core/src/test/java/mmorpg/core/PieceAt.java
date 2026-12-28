package mmorpg.core;
import java.util.List;
import mmorpg.core.field.*;
public final class PieceAt {
    public static void main(String[] a) {
        if (a[0].equals("dump")) {
            FieldTerrain t0 = new FieldTerrain(FieldPlan.get());
            List<FieldBuild.Piece> ps0 = FieldBuild.pieces(t0);
            for (int k = 1; k < a.length; k++) {
                FieldBuild.Piece p = ps0.get(Integer.parseInt(a[k]));
                System.out.println("#" + a[k] + " " + FieldOverlapScan.label(p));
                if (p instanceof Blueprint.Ops o) for (Blueprint.Box b : o.boxes()) System.out.println("  " + b.x1() + "," + b.y1() + "," + b.z1() + " .. " + b.x2() + "," + b.y2() + "," + b.z2() + " " + b.block().replace("minecraft:", ""));
            }
            return;
        }
        int x = Integer.parseInt(a[0]), z = Integer.parseInt(a[1]);
        FieldTerrain t = new FieldTerrain(FieldPlan.get());
        List<FieldBuild.Piece> ps = FieldBuild.pieces(t);
        FieldTerrain.Column c = new FieldTerrain.Column();
        t.sample(x, z, c);
        System.out.println("ground " + c.ground);
        for (int i = 0; i < ps.size(); i++) {
            FieldBuild.Piece p = ps.get(i);
            if (x < p.minX() || x > p.maxX() || z < p.minZ() || z > p.maxZ()) continue;
            if (FieldOverlapScan.groundLayer(p)) continue;
            StringBuilder sb = new StringBuilder();
            p.column(x, z, c, (y, b) -> { if (y > c.ground) sb.append(y).append(':').append(b.replace("minecraft:", "")).append(' '); });
            System.out.println("#" + i + " " + FieldOverlapScan.label(p) + " bbox x " + p.minX() + ".." + p.maxX() + " z " + p.minZ() + ".." + p.maxZ() + "\n   " + sb);
        }
    }
}

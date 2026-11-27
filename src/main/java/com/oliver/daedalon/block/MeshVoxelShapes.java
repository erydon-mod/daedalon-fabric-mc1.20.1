package com.oliver.daedalon.block;

import net.minecraft.util.shape.ArrayVoxelShape;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.BitSetVoxelSet;
import net.minecraft.util.shape.VoxelShape;
import java.io.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;

/** Shared voxel occupancy of the bundled, definition-fitted world meshes. No client resources or material lookups. */
public final class MeshVoxelShapes {
    private MeshVoxelShapes() {}

    public static VoxelShape shape(String mesh) {
        return pose(mesh, 0, 1, 1, 1, .5, 0, .5);
    }

    /** Clockwise eighth-turns about the source block centre, then world-axis scale and translation. */
    public static VoxelShape pose(String mesh, int turns, double sx, double sy, double sz,
                                  double centerX, double baseY, double centerZ) {
        return pose(mesh, turns, false, sx, sy, sz, centerX, baseY, centerZ);
    }

    /** Ceiling panels tip the authored Y axis towards +Z before the usual horizontal rotation. */
    static VoxelShape pose(String mesh, int turns, boolean ceiling, double sx, double sy, double sz,
                           double centerX, double baseY, double centerZ) {
        int eighth = Math.floorMod(turns, 8);
        Grid[] pair = Sources.GRIDS.get(mesh);
        if (pair == null || pair[eighth & 1] == null) throw new IllegalArgumentException("Missing decor shape " + mesh + "/" + eighth);
        return pair[eighth & 1].shape(eighth / 2, ceiling, sx, sy, sz, centerX, baseY, centerZ);
    }

    /** The editable base is a square prism with a sloping underside, in the same yaw as the fitted ornament. */
    static VoxelShape finialBase(FinialSupport.Fit fit) {
        double half = fit.baseWidth() * .5, c = Math.cos(fit.yaw()), s = Math.sin(fit.yaw());
        double reach = (Math.abs(c) + Math.abs(s)) * half;
        double lowest = fit.planeY() - half * (Math.abs(fit.gradientX() * c + fit.gradientZ() * s)
                + Math.abs(-fit.gradientX() * s + fit.gradientZ() * c));
        int n = Math.max(1, (int)Math.ceil(2 * reach * 24));
        int ny = Math.max(1, (int)Math.ceil((fit.bodyY() - lowest) * 24));
        double[] xs = coordinates(fit.centreX() - reach, fit.centreX() + reach, n);
        double[] zs = coordinates(fit.centreZ() - reach, fit.centreZ() + reach, n);
        double[] ys = coordinates(lowest, fit.bodyY(), ny);
        double radius = (Math.abs(c) + Math.abs(s)) * reach / n;
        BitSetVoxelSet cells = new BitSetVoxelSet(n, ny, n);
        for (int x=0; x<n; x++) for (int z=0; z<n; z++) {
            double dx = (xs[x] + xs[x+1]) * .5 - fit.centreX();
            double dz = (zs[z] + zs[z+1]) * .5 - fit.centreZ();
            if (Math.abs(dx*c + dz*s) > half + radius || Math.abs(-dx*s + dz*c) > half + radius) continue;
            double bottom = fit.bottom(fit.centreX()+dx, fit.centreZ()+dz)
                    - (Math.abs(fit.gradientX()) + Math.abs(fit.gradientZ())) * reach/n;
            for (int y=0; y<ny; y++) if (ys[y+1] > bottom) cells.set(x,y,z);
        }
        return new PositionedShape(cells,xs,ys,zs);
    }

    private static double[] coordinates(double start, double end, int cells) {
        double[] points = new double[cells+1];
        for (int i=0; i<=cells; i++) points[i] = start + (end-start)*i/cells;
        return points;
    }

    private record Pose(int turns, boolean ceiling, double sx, double sy, double sz, double x, double y, double z) {}
    private record Oriented(BitSetVoxelSet cells, double[] min, double[] max, int[] sizes) {}
    private static final class Grid {
        final int[] sizes = new int[3];
        final double[] min = new double[3], max = new double[3];
        final BitSet occupied;
        final Map<Integer, Oriented> orientations = new ConcurrentHashMap<>();
        final Map<Pose,VoxelShape> shapes = new ConcurrentHashMap<>();

        Grid(DataInputStream in) throws IOException {
            for (int axis=0; axis<3; axis++) {
                sizes[axis]=in.readUnsignedShort(); min[axis]=in.readDouble(); max[axis]=in.readDouble();
            }
            occupied = BitSet.valueOf(in.readNBytes(in.readInt()));
        }

        VoxelShape shape(int turns, boolean ceiling, double sx, double sy, double sz, double x, double y, double z) {
            return shapes.computeIfAbsent(new Pose(turns,ceiling,sx,sy,sz,x,y,z), this::create);
        }

        VoxelShape create(Pose p) {
            Oriented g = orientations.computeIfAbsent(p.turns + (p.ceiling ? 4 : 0), this::orient);
            return new PositionedShape(g.cells, axis(g,0,p.sx,p.x), axis(g,1,p.sy,p.y), axis(g,2,p.sz,p.z));
        }

        Oriented orient(int index) {
            // Signed axis codes refer to source X=1, Y=2, Z=3. Coordinate lists and occupancy use the same permutation.
            int right = 1, up = index >= 4 ? -3 : 2, forward = index >= 4 ? 2 : 3;
            for(int step=0;step<(index & 3);step++) {int next=-forward; forward=right; right=next;}
            int[] axes = {right,up,forward}, counts = new int[3];
            double[] low = new double[3], high = new double[3];
            for(int i=0;i<3;i++) {
                int a=Math.abs(axes[i])-1;
                counts[i]=sizes[a]; low[i]=axes[i]>0 ? min[a] : -max[a]; high[i]=axes[i]>0 ? max[a] : -min[a];
            }
            BitSetVoxelSet cells=new BitSetVoxelSet(counts[0],counts[1],counts[2]);
            int[] source=new int[3];
            for(int bit=occupied.nextSetBit(0);bit>=0;bit=occupied.nextSetBit(bit+1)) {
                source[2]=bit%sizes[2]; source[1]=bit/sizes[2]%sizes[1]; source[0]=bit/(sizes[1]*sizes[2]);
                cells.set(at(source,right), at(source,up), at(source,forward));
            }
            return new Oriented(cells,low,high,counts);
        }

        int at(int[] point, int axis) {
            int i=Math.abs(axis)-1;
            return axis>0 ? point[i] : sizes[i]-1-point[i];
        }

        static double[] axis(Oriented g, int axis, double scale, double origin) {
            int count=g.sizes[axis];
            double[] points=new double[count+1];
            for(int i=0;i<=count;i++) points[i]=origin+scale*(g.min[axis]+(g.max[axis]-g.min[axis])*i/count);
            return points;
        }
    }

    /** Vanilla enumerates the boxes of an arbitrary shape for each ray. These grids have uniform cell spacing. */
    private static final class PositionedShape extends ArrayVoxelShape {
        private final double[] low, high, step;
        private final int[] counts;
        PositionedShape(BitSetVoxelSet cells, double[] x, double[] y, double[] z) {
            super(cells,x,y,z);
            counts = new int[]{x.length-1, y.length-1, z.length-1};
            low = new double[]{x[0], y[0], z[0]};
            high = new double[]{x[counts[0]], y[counts[1]], z[counts[2]]};
            step = new double[]{(high[0]-low[0])/counts[0], (high[1]-low[1])/counts[1], (high[2]-low[2])/counts[2]};
        }

        @Override public BlockHitResult raycast(Vec3d start, Vec3d end, BlockPos pos) {
            Vec3d delta = end.subtract(start);
            if (delta.lengthSquared() < 1e-7) return null;
            double[] origin = {start.x-pos.getX(), start.y-pos.getY(), start.z-pos.getZ()};
            double[] direction = {delta.x,delta.y,delta.z};
            int[] cell = new int[3], sign = new int[3];
            double[] next = new double[3], stride = new double[3];
            double entry = 0, exit = 1;
            int normal = -1;
            for (int i=0; i<3; i++) {
                cell[i] = (int)Math.floor((origin[i]+direction[i]*.001-low[i])/step[i]);
                if (Math.abs(direction[i]) < 1.e-12) {
                    if (origin[i] < low[i]-1e-7 || origin[i] > high[i]+1e-7) return null;
                    // Vanilla's box tests accept a tiny overlap on faces parallel to the ray.
                    // Keep that tie-breaking when a ray follows the plane between occupied/empty cells.
                    double plane = Math.rint((origin[i]-low[i])/step[i]);
                    if (Math.abs(origin[i]-low[i]-plane*step[i]) <= 1e-7) return super.raycast(start,end,pos);
                    continue;
                }
                sign[i] = direction[i] > 0 ? 1 : -1;
                double a = (low[i]-origin[i])/direction[i], b = (high[i]-origin[i])/direction[i];
                double near = Math.min(a,b);
                if (near > entry) {entry=near; normal=i;}
                exit=Math.min(exit,Math.max(a,b));
                if (entry>=exit) return null;
            }
            // Match vanilla's small forward probe for rays starting inside a block.
            if (inside(cell) && voxels.contains(cell[0],cell[1],cell[2])) {
                return new BlockHitResult(start.add(delta.multiply(.001)), Direction.getFacing(delta.x,delta.y,delta.z).getOpposite(),pos,true);
            }
            for (int i=0;i<3;i++) {
                double local=(origin[i]+direction[i]*entry-low[i])/step[i];
                int index=sign[i]<0 ? (int)Math.ceil(local)-1 : (int)Math.floor(local);
                cell[i]=Math.max(0,Math.min(counts[i]-1,index));
                if (sign[i]==0) {next[i]=stride[i]=Double.POSITIVE_INFINITY; continue;}
                double edge=low[i]+(cell[i]+(sign[i]>0?1:0))*step[i];
                next[i]=(edge-origin[i])/direction[i];
                stride[i]=step[i]/Math.abs(direction[i]);
            }
            double t=entry;
            while (t<exit && inside(cell)) {
                if (voxels.contains(cell[0],cell[1],cell[2]) && normal>=0) {
                    Direction face = switch(normal) {
                        case 0 -> sign[0]>0 ? Direction.WEST : Direction.EAST;
                        case 1 -> sign[1]>0 ? Direction.DOWN : Direction.UP;
                        default -> sign[2]>0 ? Direction.NORTH : Direction.SOUTH;
                    };
                    return new BlockHitResult(start.add(delta.multiply(t)),face,pos,false);
                }
                t=Math.min(next[0],Math.min(next[1],next[2]));
                normal=-1;
                for (int i=0;i<3;i++) if (next[i]<=t+1.e-13) {
                    if (normal<0) normal=i;
                    cell[i]+=sign[i]; next[i]+=stride[i];
                }
            }
            return null;
        }

        private boolean inside(int[] c) {
            return c[0]>=0 && c[0]<counts[0] && c[1]>=0 && c[1]<counts[1] && c[2]>=0 && c[2]<counts[2];
        }
    }

    private static final class Sources {
        static final Map<String,Grid[]> GRIDS=read();

        static Map<String,Grid[]> read() {
            String path="/data/daedalon/geometry/decor_collision.bin.gz";
            try (var raw=Objects.requireNonNull(MeshVoxelShapes.class.getResourceAsStream(path), path);
                 var in=new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)))) {
                if(in.readInt()!=0x44435631) throw new IOException("Unsupported collision grid format");
                Map<String,Grid[]> result=new HashMap<>();
                for(String key; !(key=in.readUTF()).isEmpty();) {
                    int angle=in.readUnsignedByte();
                    result.computeIfAbsent(key,ignored -> new Grid[2])[angle]=new Grid(in);
                }
                return Map.copyOf(result);
            } catch(IOException e) {throw new UncheckedIOException("Cannot read "+path,e);}
        }
    }
}

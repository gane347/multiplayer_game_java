package server.npc;

import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.*;

public final class NpcNavigator {
    private static final int GRID = 10;
    private final double half;
    private final int width, height, cols, rows;
    private final List<Rectangle2D> obstacles = new ArrayList<>();

    public NpcNavigator(int width, int height, double half, List<? extends Rectangle2D> blocks) {
        this.width = width; this.height = height; this.half = half;
        cols = width / GRID + 1; rows = height / GRID + 1;
        for (Rectangle2D b : blocks) {
            double pad = half + 1;
            obstacles.add(new Rectangle2D.Double(b.getX()-pad, b.getY()-pad,
                    b.getWidth()+2*pad, b.getHeight()+2*pad));
        }
    }

    public boolean free(Point2D p) {
        if (p.getX()<half || p.getY()<half || p.getX()>width-half || p.getY()>height-half) return false;
        for (Rectangle2D b : obstacles) if (b.contains(p)) return false;
        return true;
    }

    public boolean clear(Point2D a, Point2D b) {
        if (!free(b)) return false;
        for (Rectangle2D obstacle : obstacles) {
            // A tank can start touching another tank's clearance margin. An escaping
            // segment must head outwards, not travel THROUGH that other tank.
            if (onOrInside(obstacle,a) && !obstacle.contains(b)) {
                double d=a.distance(b);
                if(d>0){
                    double t=Math.min(1,0.1/d);
                    Point2D probe=new Point2D.Double(a.getX()+(b.getX()-a.getX())*t,
                            a.getY()+(b.getY()-a.getY())*t);
                    if(depth(obstacle,probe)<=depth(obstacle,a)+1e-8)continue;
                }
            }
            if (obstacle.intersectsLine(a.getX(), a.getY(), b.getX(), b.getY())) return false;
        }
        return true;
    }

    private static boolean onOrInside(Rectangle2D r, Point2D p) {
        return p.getX()>=r.getMinX() && p.getX()<=r.getMaxX()
                && p.getY()>=r.getMinY() && p.getY()<=r.getMaxY();
    }

    private static double depth(Rectangle2D r, Point2D p) {
        return Math.max(0,Math.min(Math.min(p.getX()-r.getMinX(),r.getMaxX()-p.getX()),
                Math.min(p.getY()-r.getMinY(),r.getMaxY()-p.getY())));
    }

    private Point2D.Double point(int index) {
        return new Point2D.Double((index%cols)*GRID, (index/cols)*GRID);
    }

    private record Node(int index, double cost, double estimated) {}

    /** A* finds long routes without scanning the entire expanded map every time. */
    public List<Point2D.Double> path(Point2D.Double start, Point2D.Double goal) {
        if (clear(start, goal)) return new ArrayList<>(List.of(goal));
        int count=cols*rows;
        // An occupied target (normally an enemy tank) cannot be reached exactly.
        // Search the local pursuit area rather than flood-filling the entire large world.
        boolean occupiedGoal=!free(goal);
        int minX=occupiedGoal?Math.max(0,(int)Math.floor((Math.min(start.x,goal.x)-350)/GRID)):0;
        int maxX=occupiedGoal?Math.min(cols-1,(int)Math.ceil((Math.max(start.x,goal.x)+350)/GRID)):cols-1;
        int minY=occupiedGoal?Math.max(0,(int)Math.floor((Math.min(start.y,goal.y)-350)/GRID)):0;
        int maxY=occupiedGoal?Math.min(rows-1,(int)Math.ceil((Math.max(start.y,goal.y)+350)/GRID)):rows-1;
        int[] previous=new int[count];
        Arrays.fill(previous,-2);
        double[] cost=new double[count];
        Arrays.fill(cost,Double.POSITIVE_INFINITY);
        PriorityQueue<Node> queue=new PriorityQueue<>(Comparator.comparingDouble(Node::estimated));
        int sx=(int)Math.round(start.x/GRID), sy=(int)Math.round(start.y/GRID);
        for(int y=Math.max(0,sy-2);y<=Math.min(rows-1,sy+2);y++)
            for(int x=Math.max(0,sx-2);x<=Math.min(cols-1,sx+2);x++){
                int i=y*cols+x; Point2D.Double p=point(i);
                if(clear(start,p)){
                    previous[i]=-1; cost[i]=start.distance(p);
                    queue.add(new Node(i,cost[i],cost[i]+p.distance(goal)));
                }
            }
        int best=-1; double bestDistance=start.distance(goal);
        int expansions=0;
        while(!queue.isEmpty() && expansions<16000){
            Node node=queue.remove();
            int i=node.index(), x=i%cols,y=i/cols;
            if(node.cost()>cost[i])continue;
            expansions++;
            Point2D.Double p=point(i);
            double distance=p.distance(goal);
            if(distance<bestDistance){bestDistance=distance;best=i;}
            if(clear(p,goal)){best=i;bestDistance=0;break;}
            for(int dy=-1;dy<=1;dy++) for(int dx=-1;dx<=1;dx++){
                int nx=x+dx,ny=y+dy;
                if((dx==0&&dy==0)||nx<minX||nx>maxX||ny<minY||ny>maxY)continue;
                int next=ny*cols+nx;
                double nextCost=cost[i]+GRID*(dx!=0&&dy!=0?Math.sqrt(2):1);
                if(nextCost<cost[next] && clear(p,point(next))){
                    previous[next]=i;cost[next]=nextCost;
                    queue.add(new Node(next,nextCost,nextCost+point(next).distance(goal)));
                }
            }
        }
        if(best<0)return new ArrayList<>();
        List<Point2D.Double> raw=new ArrayList<>();
        for(int i=best;i>=0;i=previous[i])raw.add(point(i));
        Collections.reverse(raw);
        if(bestDistance==0)raw.add(goal);
        List<Point2D.Double> result=new ArrayList<>();
        Point2D.Double from=start;
        for(int i=0;i<raw.size();){
            int next=raw.size()-1;
            while(next>i&&!clear(from,raw.get(next)))next--;
            from=raw.get(next);result.add(from);i=next+1;
        }
        return result;
    }
}

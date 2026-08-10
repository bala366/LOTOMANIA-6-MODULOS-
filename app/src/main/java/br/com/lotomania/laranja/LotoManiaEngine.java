
package br.com.lotomania.laranja;

import java.util.*;

public final class LotoManiaEngine {
    private LotoManiaEngine(){}

    public interface Progress { void onProgress(String s); }

    public static final class PairStat {
        public final int a,b,together,recentTogether,gap;
        public final double score;
        PairStat(int a,int b,int together,int recentTogether,int gap,double score){
            this.a=a;this.b=b;this.together=together;this.recentTogether=recentTogether;this.gap=gap;this.score=score;
        }
    }

    public static final class Block5 {
        public final int[] nums;
        public final double score;
        public final int hit5,hit4,hit3;
        Block5(int[] nums,double score,int hit5,int hit4,int hit3){
            this.nums=nums;this.score=score;this.hit5=hit5;this.hit4=hit4;this.hit3=hit3;
        }
    }

    public static final class CoreCandidate {
        public final int[] nums;
        public final double score;
        public final int fullHits,partialHits;
        CoreCandidate(int[] nums,double score,int fullHits,int partialHits){
            this.nums=nums;this.score=score;this.fullHits=fullHits;this.partialHits=partialHits;
        }
    }

    public static final class Model {
        public final List<int[]> draws;
        public final int[] last;
        public final int[] fail80;
        public final int[] freqAll=new int[101],freqRecent=new int[101],gap=new int[101];
        public final int[][] pairAll=new int[101][101],pairRecent=new int[101][101];

        public Model(List<int[]> draws){
            if(draws==null||draws.size()<10) throw new IllegalArgumentException("Base insuficiente");
            this.draws=draws;
            this.last=draws.get(draws.size()-1).clone();

            boolean[] lastMark=new boolean[101];
            for(int n:last) lastMark[n]=true;
            fail80=new int[80];
            int k=0;
            for(int n=1;n<=100;n++){
                if(!lastMark[n]) fail80[k++]=n;
            }

            int rs=Math.max(0,draws.size()-80);
            for(int i=0;i<draws.size();i++){
                int[] d=draws.get(i);
                for(int n:d){
                    freqAll[n]++;
                    if(i>=rs)freqRecent[n]++;
                }
                for(int a=0;a<20;a++)for(int b=a+1;b<20;b++){
                    int x=Math.min(d[a],d[b]),y=Math.max(d[a],d[b]);
                    pairAll[x][y]++;
                    if(i>=rs)pairRecent[x][y]++;
                }
            }

            for(int n=1;n<=100;n++){
                gap[n]=draws.size();
                for(int i=draws.size()-1;i>=0;i--){
                    if(contains(draws.get(i),n)){
                        gap[n]=draws.size()-1-i;
                        break;
                    }
                }
            }
        }
    }

    public static List<PairStat> rankAllPairs(Model m){
        ArrayList<PairStat> out=new ArrayList<>(4950);
        for(int a=1;a<=100;a++)for(int b=a+1;b<=100;b++){
            int g=0;
            for(int i=m.draws.size()-1;i>=0;i--){
                int[] d=m.draws.get(i);
                if(!(contains(d,a)&&contains(d,b)))g++; else break;
            }
            double score=m.pairRecent[a][b]*2.2+m.pairAll[a][b]*0.12+Math.min(g,12)*0.45;
            out.add(new PairStat(a,b,m.pairAll[a][b],m.pairRecent[a][b],g,score));
        }
        out.sort((x,y)->Double.compare(y.score,x.score));
        return out;
    }

    public static List<CoreCandidate> rankLastResultCores(Model m,int size,int topK,Progress progress){
        if(size<16||size>18) throw new IllegalArgumentException("Use 16, 17 ou 18");
        PriorityQueue<CoreCandidate> pq=new PriorityQueue<>(Comparator.comparingDouble(c->c.score));
        int total=combCount(20,size);
        int[] done=new int[]{0};
        combineCore(m.last,size,0,0,new int[size],m,pq,topK,progress,done,total);
        ArrayList<CoreCandidate> out=new ArrayList<>(pq);
        out.sort((a,b)->Double.compare(b.score,a.score));
        return out;
    }

    private static void combineCore(int[] base,int k,int idx,int chosen,int[] cur,Model m,
                                    PriorityQueue<CoreCandidate> pq,int topK,Progress progress,int[] done,int total){
        if(chosen==k){
            int[] g=cur.clone();
            Arrays.sort(g);
            int full=0,partial=0;
            double recent=0;
            for(int i=0;i<m.draws.size();i++){
                int h=overlap(g,m.draws.get(i));
                if(h==k)full++;
                if(h>=k-3)partial++;
                if(i>=Math.max(0,m.draws.size()-80))recent+=h;
            }
            double pair=0;int pc=0;
            for(int i=0;i<g.length;i++)for(int j=i+1;j<g.length;j++){
                pair+=m.pairRecent[Math.min(g[i],g[j])][Math.max(g[i],g[j])];
                pc++;
            }
            pair/=Math.max(1,pc);
            double score=partial*2.0+full*6.0+recent*0.12+pair*0.8;
            offerCore(pq,new CoreCandidate(g,score,full,partial),topK);
            done[0]++;
            if(progress!=null && done[0]%500==0)progress.onProgress(done[0]+" / "+total+" núcleos");
            return;
        }

        int need=k-chosen;
        for(int i=idx;i<=base.length-need;i++){
            cur[chosen]=base[i];
            combineCore(base,k,i+1,chosen+1,cur,m,pq,topK,progress,done,total);
        }
    }

    public static List<Block5> scanAllBlocks5(Model m,int topK,Progress progress){
        PriorityQueue<Block5> pq=new PriorityQueue<>(Comparator.comparingDouble(b->b.score));
        long[] done=new long[]{0};
        combine5(m.fail80,0,0,new int[5],m,pq,topK,progress,done);
        ArrayList<Block5> out=new ArrayList<>(pq);
        out.sort((a,b)->Double.compare(b.score,a.score));
        return out;
    }

    private static void combine5(int[] f,int idx,int chosen,int[] cur,Model m,PriorityQueue<Block5> pq,
                                 int topK,Progress progress,long[] done){
        if(chosen==5){
            int[] g=cur.clone();
            Arrays.sort(g);

            int h5=0,h4=0,h3=0;
            double recent=0;
            for(int i=0;i<m.draws.size();i++){
                int h=overlap(g,m.draws.get(i));
                if(h==5)h5++;
                else if(h==4)h4++;
                else if(h==3)h3++;

                if(i>=Math.max(0,m.draws.size()-80))recent+=h;
            }

            double pair=0;int pc=0;
            for(int i=0;i<5;i++)for(int j=i+1;j<5;j++){
                pair+=m.pairRecent[Math.min(g[i],g[j])][Math.max(g[i],g[j])];
                pc++;
            }
            pair/=pc;

            double score=h5*12.0+h4*4.0+h3*1.2+recent*0.10+pair*0.65;
            offerBlock(pq,new Block5(g,score,h5,h4,h3),topK);

            done[0]++;
            if(progress!=null && done[0]%100000==0){
                progress.onProgress(done[0]+" / 24040016 tijolinhos");
            }
            return;
        }

        int need=5-chosen;
        for(int i=idx;i<=f.length-need;i++){
            cur[chosen]=f[i];
            combine5(f,i+1,chosen+1,cur,m,pq,topK,progress,done);
        }
    }

    public static int[] buildGame50FromBlocks(Model m,List<Block5> blocks){
        LinkedHashSet<Integer> set=new LinkedHashSet<>();

        for(Block5 b:blocks){
            for(int n:b.nums){
                set.add(n);
                if(set.size()>=40)break;
            }
            if(set.size()>=40)break;
        }

        ArrayList<Integer> fails=new ArrayList<>();
        for(int n:m.fail80)fails.add(n);
        fails.sort((a,b)->Double.compare(numberTrend(m,b),numberTrend(m,a)));
        for(int n:fails){
            if(set.size()>=40)break;
            set.add(n);
        }

        ArrayList<Integer> last=new ArrayList<>();
        for(int n:m.last)last.add(n);
        last.sort((a,b)->Double.compare(numberTrend(m,b),numberTrend(m,a)));
        for(int n:last){
            if(set.size()>=50)break;
            set.add(n);
        }

        int[] g=new int[50];
        int k=0;
        for(int n:set)g[k++]=n;
        Arrays.sort(g);
        return g;
    }


    public static int[] buildGame50FromPairs(Model m,List<PairStat> pairs){
        double[] pairScore=new double[101];

        int limit=Math.min(250,pairs.size());
        for(int i=0;i<limit;i++){
            PairStat p=pairs.get(i);
            double w=(limit-i)*1.0 + p.score;
            pairScore[p.a]+=w;
            pairScore[p.b]+=w;
        }

        ArrayList<Integer> fail=new ArrayList<>();
        ArrayList<Integer> last=new ArrayList<>();

        boolean[] lastMark=new boolean[101];
        for(int n:m.last)lastMark[n]=true;

        for(int n=1;n<=100;n++){
            if(lastMark[n])last.add(n);
            else fail.add(n);
        }

        Comparator<Integer> cmp=(a,b)->Double.compare(
                pairScore[b]+numberTrend(m,b)*2.0,
                pairScore[a]+numberTrend(m,a)*2.0
        );

        fail.sort(cmp);
        last.sort(cmp);

        int[] game=new int[50];
        int k=0;

        // Estrutura padrão: 40 das 80 falhas + 10 das 20 do último resultado.
        for(int i=0;i<40;i++)game[k++]=fail.get(i);
        for(int i=0;i<10;i++)game[k++]=last.get(i);

        Arrays.sort(game);
        return game;
    }

    public static List<CoreCandidate> rankFail16(Model m,int topK){
        // Constrói candidatos fortes sem tentar C(80,16), que é impraticável.
        ArrayList<Integer> pool=new ArrayList<>();
        for(int n:m.fail80)pool.add(n);

        pool.sort((a,b)->Double.compare(numberTrend(m,b),numberTrend(m,a)));

        PriorityQueue<CoreCandidate> pq=
                new PriorityQueue<>(Comparator.comparingDouble(c->c.score));

        // 80 janelas diversificadas.
        for(int shift=0;shift<80;shift++){
            LinkedHashSet<Integer> set=new LinkedHashSet<>();

            for(int step=0;step<80 && set.size()<16;step++){
                set.add(pool.get((shift+step*7)%80));
            }

            int[] g=new int[16];
            int z=0;
            for(int n:set)g[z++]=n;
            Arrays.sort(g);

            int partial=0;
            double recent=0;
            double pair=0;
            int pc=0;

            for(int i=0;i<m.draws.size();i++){
                int h=overlap(g,m.draws.get(i));
                if(h>=8)partial++;
                if(i>=Math.max(0,m.draws.size()-80))recent+=h;
            }

            for(int i=0;i<g.length;i++)for(int j=i+1;j<g.length;j++){
                pair+=m.pairRecent[Math.min(g[i],g[j])][Math.max(g[i],g[j])];
                pc++;
            }

            pair/=Math.max(1,pc);

            double score=partial*2.5+recent*0.25+pair*1.2;

            offerCore(pq,new CoreCandidate(g,score,0,partial),topK);
        }

        ArrayList<CoreCandidate> out=new ArrayList<>(pq);
        out.sort((a,b)->Double.compare(b.score,a.score));
        return out;
    }

    public static int[][] chooseTwo16(Model m,List<CoreCandidate> ranked){
        CoreCandidate a=null,b=null;
        double best=-1;

        for(int i=0;i<ranked.size();i++){
            for(int j=i+1;j<ranked.size();j++){
                if(overlap(ranked.get(i).nums,ranked.get(j).nums)==0){
                    double s=ranked.get(i).score+ranked.get(j).score;
                    if(s>best){best=s;a=ranked.get(i);b=ranked.get(j);}
                }
            }
        }

        if(a!=null)return new int[][]{a.nums,b.nums};

        // Fallback garantido: 32 melhores dezenas individuais das 80 falhas,
        // divididas em dois grupos de 16.
        ArrayList<Integer> pool=new ArrayList<>();
        for(int n:m.fail80)pool.add(n);
        pool.sort((x,y)->Double.compare(numberTrend(m,y),numberTrend(m,x)));

        int[] x=new int[16],y=new int[16];
        for(int i=0;i<16;i++)x[i]=pool.get(i);
        for(int i=0;i<16;i++)y[i]=pool.get(i+16);
        Arrays.sort(x);Arrays.sort(y);
        return new int[][]{x,y};
    }

    public static int[] merge32Plus18(int[][] two16,int[] eighteen){
        int[] game=new int[50];
        int k=0;
        for(int n:two16[0])game[k++]=n;
        for(int n:two16[1])game[k++]=n;
        for(int n:eighteen)game[k++]=n;
        Arrays.sort(game);
        return game;
    }

    public static int[] buildGame50FromMixed(Model m,List<Block5> blocks){
        double[] score=new double[101];

        for(int i=0;i<blocks.size();i++){
            Block5 b=blocks.get(i);
            double w=(blocks.size()-i)+b.score;
            for(int n:b.nums)score[n]+=w;
        }

        boolean[] lastMark=new boolean[101];
        for(int n:m.last)lastMark[n]=true;

        ArrayList<Integer> fail=new ArrayList<>(),last=new ArrayList<>();

        for(int n=1;n<=100;n++){
            if(lastMark[n])last.add(n);else fail.add(n);
        }

        Comparator<Integer> cmp=(a,b)->Double.compare(
                score[b]+numberTrend(m,b),
                score[a]+numberTrend(m,a)
        );

        fail.sort(cmp);
        last.sort(cmp);

        int[] game=new int[50];
        int k=0;
        for(int i=0;i<40;i++)game[k++]=fail.get(i);
        for(int i=0;i<10;i++)game[k++]=last.get(i);
        Arrays.sort(game);
        return game;
    }

    public static double numberTrend(Model m,int n){
        return m.freqRecent[n]*1.5+m.freqAll[n]*0.08+Math.min(m.gap[n],12)*0.4;
    }

    private static void offerBlock(PriorityQueue<Block5> pq,Block5 b,int k){
        if(pq.size()<k)pq.offer(b);
        else if(b.score>pq.peek().score){pq.poll();pq.offer(b);}
    }

    private static void offerCore(PriorityQueue<CoreCandidate> pq,CoreCandidate c,int k){
        if(pq.size()<k)pq.offer(c);
        else if(c.score>pq.peek().score){pq.poll();pq.offer(c);}
    }


    public static final class RepeatedTen {
        public final int[] nums;
        public int occurrences;
        public final int[] recent5 = new int[5];
        public double trend;
        public double score;

        RepeatedTen(int[] nums) {
            this.nums = nums;
        }
    }

    public static List<RepeatedTen> repeatedTenCores(Model m, int topK, Progress progress) {
        HashMap<String, RepeatedTen> map = new HashMap<>();

        long total = (long) m.draws.size() * (m.draws.size() - 1) / 2;
        long done = 0;

        for (int i = 0; i < m.draws.size(); i++) {
            for (int j = 0; j < i; j++) {
                int[] inter = intersectionExactly10(m.draws.get(i), m.draws.get(j));

                if (inter != null) {
                    String key = keyOf(inter);
                    RepeatedTen item = map.get(key);

                    if (item == null) {
                        item = new RepeatedTen(inter);
                        map.put(key, item);
                    }

                    item.occurrences++;
                }

                done++;

                if (progress != null && done % 250000 == 0) {
                    progress.onProgress(done + " / " + total + " cruzamentos");
                }
            }
        }

        ArrayList<RepeatedTen> ranked = new ArrayList<>();

        int start = Math.max(0, m.draws.size() - 5);

        for (RepeatedTen item : map.values()) {
            int p = 0;

            for (int i = start; i < m.draws.size(); i++) {
                item.recent5[p++] = overlap(item.nums, m.draws.get(i));
            }

            while (p < 5) item.recent5[p++] = 0;

            double delta = 0.0;

            for (int i = 1; i < 5; i++) {
                delta += item.recent5[i] - item.recent5[i - 1];
            }

            item.trend = delta / 4.0;

            double recentWeighted =
                    item.recent5[0] * 1.0 +
                    item.recent5[1] * 2.0 +
                    item.recent5[2] * 3.0 +
                    item.recent5[3] * 4.0 +
                    item.recent5[4] * 5.0;

            item.score =
                    item.occurrences * 12.0 +
                    recentWeighted * 0.8 +
                    item.trend * 8.0;

            ranked.add(item);
        }

        ranked.sort((a, b) -> Double.compare(b.score, a.score));

        if (ranked.size() > topK) {
            return new ArrayList<>(ranked.subList(0, topK));
        }

        return ranked;
    }

    public static List<Block5> mixed4Plus1(Model m, List<RepeatedTen> cores, int topK) {
        HashMap<String, Double> candidates = new HashMap<>();

        int limit = Math.min(50, cores.size());

        for (int ci = 0; ci < limit; ci++) {
            RepeatedTen core = cores.get(ci);

            ArrayList<Integer> from80 = new ArrayList<>();
            ArrayList<Integer> from20 = new ArrayList<>();

            for (int n : core.nums) {
                if (Arrays.binarySearch(m.last, n) >= 0) {
                    from20.add(n);
                } else {
                    from80.add(n);
                }
            }

            if (from80.size() < 4 || from20.isEmpty()) continue;

            for (int a = 0; a < from80.size() - 3; a++)
                for (int b = a + 1; b < from80.size() - 2; b++)
                    for (int c = b + 1; c < from80.size() - 1; c++)
                        for (int d = c + 1; d < from80.size(); d++)
                            for (int x : from20) {
                                int[] g = new int[]{
                                        from80.get(a),
                                        from80.get(b),
                                        from80.get(c),
                                        from80.get(d),
                                        x
                                };

                                Arrays.sort(g);

                                String key = keyOf(g);

                                candidates.put(
                                        key,
                                        candidates.getOrDefault(key, 0.0) + core.score
                                );
                            }
        }

        PriorityQueue<Block5> pq =
                new PriorityQueue<>(Comparator.comparingDouble(b -> b.score));

        for (Map.Entry<String, Double> e : candidates.entrySet()) {
            String[] parts = e.getKey().split(",");

            int[] g = new int[5];

            for (int i = 0; i < 5; i++) {
                g[i] = Integer.parseInt(parts[i]);
            }

            int h5 = 0;
            int h4 = 0;
            int h3 = 0;

            for (int[] draw : m.draws) {
                int h = overlap(g, draw);

                if (h == 5) h5++;
                else if (h == 4) h4++;
                else if (h == 3) h3++;
            }

            double score =
                    e.getValue() +
                    h5 * 10.0 +
                    h4 * 3.0 +
                    h3 * 0.8;

            offerBlock(
                    pq,
                    new Block5(g, score, h5, h4, h3),
                    topK
            );
        }

        ArrayList<Block5> out = new ArrayList<>(pq);

        out.sort((a, b) -> Double.compare(b.score, a.score));

        return out;
    }

    private static int[] intersectionExactly10(int[] a, int[] b) {
        int[] tmp = new int[20];

        int i = 0;
        int j = 0;
        int k = 0;

        while (i < a.length && j < b.length) {
            if (a[i] == b[j]) {
                tmp[k++] = a[i];
                i++;
                j++;
            } else if (a[i] < b[j]) {
                i++;
            } else {
                j++;
            }
        }

        return k == 10 ? Arrays.copyOf(tmp, 10) : null;
    }

    private static String keyOf(int[] a) {
        StringBuilder s = new StringBuilder();

        for (int i = 0; i < a.length; i++) {
            if (i > 0) s.append(',');
            s.append(a[i]);
        }

        return s.toString();
    }

    public static int[] parseDrawLine(String line){
        if(line==null)return null;
        String[] parts=line.trim().split("[^0-9]+");
        ArrayList<Integer> vals=new ArrayList<>();

        for(String p:parts){
            if(p.isEmpty())continue;
            try{
                int x=Integer.parseInt(p);
                if(x==0)x=100;
                vals.add(x);
            }catch(Exception ignored){}
        }

        for(int start=vals.size()-20;start>=0;start--){
            int[] a=new int[20];
            boolean[] seen=new boolean[101];
            boolean ok=true;
            for(int j=0;j<20;j++){
                int n=vals.get(start+j);
                if(n<1||n>100||seen[n]){
                    ok=false;
                    break;
                }
                seen[n]=true;
                a[j]=n;
            }
            if(ok){
                Arrays.sort(a);
                return a;
            }
        }
        return null;
    }

    public static String display(int n){
        return n==100 ? "00" : String.format(Locale.US,"%02d",n);
    }

    private static boolean contains(int[] a,int n){
        return Arrays.binarySearch(a,n)>=0;
    }

    private static int overlap(int[] a,int[] b){
        int i=0,j=0,c=0;
        while(i<a.length&&j<b.length){
            if(a[i]==b[j]){c++;i++;j++;}
            else if(a[i]<b[j])i++;
            else j++;
        }
        return c;
    }

    private static int combCount(int n,int r){
        long x=1;
        for(int i=1;i<=r;i++)x=x*(n-r+i)/i;
        return (int)x;
    }

    // ================= MÓDULO 5 — CAMPEÃO DUPLO: JOGO + ESPELHO =================

    public static final class DualScore {
        public final int[] game,mirror;
        public final double gameScore,mirrorScore,balanceScore,totalScore;
        public final int gameBest,mirrorBest,game16plus,mirror16plus;
        public final String report;

        DualScore(
                int[] game,int[] mirror,
                double gameScore,double mirrorScore,double balanceScore,double totalScore,
                int gameBest,int mirrorBest,int game16plus,int mirror16plus,
                String report
        ){
            this.game=game;this.mirror=mirror;
            this.gameScore=gameScore;this.mirrorScore=mirrorScore;
            this.balanceScore=balanceScore;this.totalScore=totalScore;
            this.gameBest=gameBest;this.mirrorBest=mirrorBest;
            this.game16plus=game16plus;this.mirror16plus=mirror16plus;
            this.report=report;
        }
    }

    static int[] mirrorOf50(int[] game){
        if(game==null||game.length!=50)
            throw new IllegalArgumentException("M5 FIX2: jogo precisa ter 50 dezenas.");

        TreeSet<Integer> chosen=new TreeSet<>();
        for(int n:game){
            if(n<1||n>100)throw new IllegalArgumentException("M5 FIX2: dezena fora de 01–00.");
            chosen.add(n);
        }

        if(chosen.size()!=50)
            throw new IllegalArgumentException("M5 FIX2: jogo contém dezenas repetidas.");

        ArrayList<Integer> rest=new ArrayList<>(50);
        for(int n=1;n<=100;n++)if(!chosen.contains(n))rest.add(n);

        if(rest.size()!=50)
            throw new IllegalStateException("M5 FIX2: espelho fechou com "+rest.size()+" dezenas.");

        int[] out=new int[rest.size()];
        for(int i=0;i<rest.size();i++)out[i]=rest.get(i);
        return out;
    }

    static double sideChampionScore(Model m,int[] side){
        int best=0;
        int hit16=0,hit17=0,hit18=0,hit19=0,hit20=0;
        double hist=0,recent=0;
        int recentStart=Math.max(0,m.draws.size()-80);

        for(int i=0;i<m.draws.size();i++){
            int h=overlap(side,m.draws.get(i));
            best=Math.max(best,h);

            // Dá peso forte para pontuações altas, sem ignorar 13–15.
            if(h>=13)hist += (h-12)*(h-12);
            if(h>=16)hit16++;
            if(h>=17)hit17++;
            if(h>=18)hit18++;
            if(h>=19)hit19++;
            if(h>=20)hit20++;

            if(i>=recentStart){
                recent += h>=13 ? (h-12)*1.8 : h*0.03;
            }
        }

        double structure=0;
        for(int n:side)structure+=numberTrend(m,n);
        structure/=50.0;

        return hist*0.45 + recent*0.75 + structure*3.0 +
               hit16*8.0 + hit17*15.0 + hit18*28.0 + hit19*50.0 + hit20*90.0 +
               best*3.0;
    }

    static int[] sideStats(Model m,int[] side){
        int best=0,hit16=0;
        for(int[] d:m.draws){
            int h=overlap(side,d);
            best=Math.max(best,h);
            if(h>=16)hit16++;
        }
        return new int[]{best,hit16};
    }

    static double dualObjective(Model m,int[] game){
        int[] mirror=mirrorOf50(game);
        double a=sideChampionScore(m,game);
        double b=sideChampionScore(m,mirror);

        // O lado mais fraco manda no ranking. Assim "resto" não entra.
        double weaker=Math.min(a,b);
        double stronger=Math.max(a,b);
        double gap=Math.abs(a-b);

        // Linhas: ideal 5/5. Aceita 4/6, mas penaliza extremos.
        int[] rows=new int[10];
        for(int n:game)rows[(n-1)/10]++;
        double rowPenalty=0;
        for(int x:rows)rowPenalty += Math.abs(x-5)*8.0;

        return weaker*1.65 + stronger*0.35 - gap*0.55 - rowPenalty;
    }

    static int[] initialDualGame(Model m,int shift){
        ArrayList<Integer> selected=new ArrayList<>(50);

        for(int row=0;row<10;row++){
            ArrayList<Integer> nums=new ArrayList<>(10);
            int start=row*10+1;
            for(int n=start;n<start+10;n++)nums.add(n);

            final int rr=row;
            nums.sort((a,b)->{
                double sa=numberTrend(m,a)+m.freqAll[a]*0.03+((a*17+shift*13+rr*7)%23)*0.08;
                double sb=numberTrend(m,b)+m.freqAll[b]*0.03+((b*17+shift*13+rr*7)%23)*0.08;
                return Double.compare(sb,sa);
            });

            for(int i=0;i<5;i++)selected.add(nums.get(i));
        }

        if(selected.size()!=50)
            throw new IllegalStateException("M5 FIX2: semente com "+selected.size()+" dezenas.");

        Collections.sort(selected);
        int[] game=new int[selected.size()];
        for(int i=0;i<selected.size();i++)game[i]=selected.get(i);
        return game;
    }

    static int[] optimizeDual(Model m,int[] seed,int rounds){
        TreeSet<Integer> chosen=new TreeSet<>();
        for(int n:seed)chosen.add(n);

        if(chosen.size()!=50)
            throw new IllegalStateException("M5 FIX2: semente não possui 50 dezenas únicas.");

        double best=dualObjective(m,toIntArray50(chosen));

        for(int round=0;round<rounds;round++){
            int bestOut=-1,bestAdd=-1;
            double bestRound=best;

            for(int row=0;row<10;row++){
                int lo=row*10+1,hi=lo+9;

                ArrayList<Integer> inside=new ArrayList<>();
                ArrayList<Integer> outside=new ArrayList<>();

                for(int n=lo;n<=hi;n++){
                    if(chosen.contains(n))inside.add(n);
                    else outside.add(n);
                }

                if(inside.size()!=5||outside.size()!=5)
                    throw new IllegalStateException("M5 FIX2: linha "+(row+1)+" perdeu equilíbrio 5/5.");

                for(int out:inside){
                    for(int add:outside){
                        TreeSet<Integer> trialSet=new TreeSet<>(chosen);
                        trialSet.remove(out);
                        trialSet.add(add);

                        if(trialSet.size()!=50)continue;

                        int[] trial=toIntArray50(trialSet);
                        double sc=dualObjective(m,trial);

                        if(sc>bestRound+0.0001){
                            bestRound=sc;
                            bestOut=out;
                            bestAdd=add;
                        }
                    }
                }
            }

            if(bestOut<0)break;

            chosen.remove(bestOut);
            chosen.add(bestAdd);

            if(chosen.size()!=50)
                throw new IllegalStateException("M5 FIX2: troca alterou cardinalidade para "+chosen.size()+".");

            best=bestRound;
        }

        return toIntArray50(chosen);
    }

    static int[] toIntArray50(Collection<Integer> values){
        if(values.size()!=50)
            throw new IllegalStateException("M5 FIX2: esperado 50, encontrado "+values.size()+".");

        int[] out=new int[50];
        int i=0;
        for(int n:values)out[i++]=n;
        return out;
    }

    public static DualScore module5DualChampion(Model m,Progress progress){
        int[] bestGame=null;
        double bestObjective=-1e100;

        // Várias sementes para não depender de uma única montagem.
        final int seeds=36;

        for(int s=0;s<seeds;s++){
            if(progress!=null){
                progress.onProgress("M5 FIX2: semente "+(s+1)+" / "+seeds+
                        " — equilibrando jogo e espelho...");
            }

            int[] seed=initialDualGame(m,s);
            int[] game=optimizeDual(m,seed,3);
            double obj=dualObjective(m,game);

            if(obj>bestObjective){
                bestObjective=obj;
                bestGame=game;
            }
        }

        if(bestGame==null)throw new IllegalStateException("Não foi possível montar o campeão duplo.");

        int[] mirror=mirrorOf50(bestGame);
        double gs=sideChampionScore(m,bestGame);
        double ms=sideChampionScore(m,mirror);
        double balance=100.0*(Math.min(gs,ms)/Math.max(1.0,Math.max(gs,ms)));

        int[] gstat=sideStats(m,bestGame);
        int[] mstat=sideStats(m,mirror);

        int[] gr=new int[10],mr=new int[10];
        for(int n:bestGame)gr[(n-1)/10]++;
        for(int n:mirror)mr[(n-1)/10]++;

        StringBuilder report=new StringBuilder();
        report.append("MÓDULO 5 — CAMPEÃO DUPLO: JOGO + ESPELHO — FIX 2\n")
              .append("Regra principal: nenhum lado pode ser tratado como resto.\n")
              .append("O ranking privilegia o lado mais fraco e penaliza desequilíbrio.\n\n")
              .append("JOGO CAMPEÃO\n")
              .append(display50(bestGame)).append("\n")
              .append("Score: ").append(String.format(Locale.US,"%.2f",gs))
              .append(" • melhor histórico: ").append(gstat[0])
              .append(" • concursos com 16+: ").append(gstat[1]).append("\n")
              .append("Linhas: ").append(Arrays.toString(gr)).append("\n\n")
              .append("ESPELHO CAMPEÃO\n")
              .append(display50(mirror)).append("\n")
              .append("Score: ").append(String.format(Locale.US,"%.2f",ms))
              .append(" • melhor histórico: ").append(mstat[0])
              .append(" • concursos com 16+: ").append(mstat[1]).append("\n")
              .append("Linhas: ").append(Arrays.toString(mr)).append("\n\n")
              .append("ÍNDICE DE EQUILÍBRIO: ")
              .append(String.format(Locale.US,"%.1f%%",balance))
              .append("\nScore conjunto: ")
              .append(String.format(Locale.US,"%.2f",bestObjective))
              .append("\n\nCada linha fica 5 dezenas no jogo e 5 no espelho.")
              .append("\nEstudo histórico; não garante premiação futura.");

        return new DualScore(
                bestGame,mirror,gs,ms,balance,bestObjective,
                gstat[0],mstat[0],gstat[1],mstat[1],report.toString()
        );
    }

    static String display50(int[] a){
        StringBuilder s=new StringBuilder();
        for(int n:a){
            if(s.length()>0)s.append(' ');
            s.append(display(n));
        }
        return s.toString();
    }


    // ================= MÓDULO 6 — BORDAS + 80 FALHAS + GRUPOS =================

    public static final int[] GROUP_PRIME_FIB = {
        1,2,3,5,7,8,11,13,17,19,21,23,29,31,34,37,41,43,47,53,
        55,59,61,67,71,73,79,83,89,97
    };

    public static final int[] GUIDE_PRIME_FIB_FAIL = {
        1,3,5,11,17,19,21,23,29,31,37,41,43,55,59,67,73,79,83,97
    };

    public static final int[] GUIDE_PURE_EVEN_FAIL = {
        6,12,14,16,20,22,26,28,32,40,44,52,62,64,66,70,80,86,96,98
    };

    public static final int[] GUIDE_PURE_ODD_FAIL = {
        9,15,25,33,51,63,65,69,81,93
    };

    public static final int[][] BORDERS = {
        // Borda 1 — anel externo, 36
        {1,2,3,4,5,6,7,8,9,10,11,20,21,30,31,40,41,50,51,60,61,70,71,80,81,90,91,92,93,94,95,96,97,98,99,100},
        // Borda 2 — segundo anel, 28
        {12,13,14,15,16,17,18,19,22,29,32,39,42,49,52,59,62,69,72,79,82,83,84,85,86,87,88,89},
        // Borda 3 — terceiro anel, 20
        {23,24,25,26,27,28,33,38,43,48,53,58,63,68,73,74,75,76,77,78},
        // Borda 4 — quarto anel, 12
        {34,35,36,37,44,47,54,57,64,65,66,67},
        // Borda 5 — miolo, 4
        {45,46,55,56}
    };

    public static final int[] BORDER_DRAW_COUNTS = {16,10,10,10,4};
    public static final int[] BORDER_FAIL_COUNTS = {20,18,10,2,0};

    public static final class BorderStudy {
        public final int index,total,drawCount,failCount,currentFail80;
        public final int pureEven,pureOdd,primeFib;
        public final int fail80Even,fail80Odd,fail80PrimeFib;
        public final int[] predictedDraw,predictedFail;

        BorderStudy(int index,int total,int drawCount,int failCount,int currentFail80,
                    int pureEven,int pureOdd,int primeFib,
                    int fail80Even,int fail80Odd,int fail80PrimeFib,
                    int[] predictedDraw,int[] predictedFail){
            this.index=index;this.total=total;this.drawCount=drawCount;this.failCount=failCount;
            this.currentFail80=currentFail80;
            this.pureEven=pureEven;this.pureOdd=pureOdd;this.primeFib=primeFib;
            this.fail80Even=fail80Even;this.fail80Odd=fail80Odd;this.fail80PrimeFib=fail80PrimeFib;
            this.predictedDraw=predictedDraw;this.predictedFail=predictedFail;
        }
    }

    public static final class Module6Result {
        public final int[] game,mirror;
        public final List<BorderStudy> borders;
        public final String report;

        Module6Result(int[] game,int[] mirror,List<BorderStudy> borders,String report){
            this.game=game;this.mirror=mirror;this.borders=borders;this.report=report;
        }
    }

    static boolean inArray6(int[] a,int n){
        return Arrays.binarySearch(a,n)>=0;
    }

    static boolean isPrimeFibGroup6(int n){
        return inArray6(GROUP_PRIME_FIB,n);
    }

    static boolean isPureEven6(int n){
        return n%2==0 && !isPrimeFibGroup6(n);
    }

    static boolean isPureOdd6(int n){
        return n%2!=0 && !isPrimeFibGroup6(n);
    }

    static boolean isGuideFail6(int n){
        return inArray6(GUIDE_PRIME_FIB_FAIL,n) ||
               inArray6(GUIDE_PURE_EVEN_FAIL,n) ||
               inArray6(GUIDE_PURE_ODD_FAIL,n);
    }

    static double individualFailScore6(Model m,int n){
        int allFails=m.draws.size()-m.freqAll[n];

        int recentWindow=Math.min(80,m.draws.size());
        int recentFails=recentWindow-m.freqRecent[n];

        boolean inCurrent80=inArray6(m.fail80,n);

        double score=0;
        // Foco principal: 80 falhas atuais.
        score += inCurrent80 ? 45.0 : -24.0;

        // Histórico de falha e persistência recente.
        score += allFails * 0.055;
        score += recentFails * 0.65;
        score += Math.min(m.gap[n],15) * 1.8;

        // Grupos são consulta/reforço, não obrigação.
        if(isGuideFail6(n))score += 10.0;
        if(isPrimeFibGroup6(n))score += 1.5;
        else if(isPureEven6(n))score += 0.8;
        else if(isPureOdd6(n))score += 0.8;

        return score;
    }

    static double coFailScore6(Model m,int a,int b){
        int recentStart=Math.max(0,m.draws.size()-100);
        int all=0,recent=0;

        for(int i=0;i<m.draws.size();i++){
            int[] d=m.draws.get(i);
            boolean failA=!contains(d,a);
            boolean failB=!contains(d,b);

            if(failA&&failB){
                all++;
                if(i>=recentStart)recent++;
            }
        }

        return all*0.015 + recent*0.12;
    }

    static double failSetScore6(Model m,Collection<Integer> set){
        ArrayList<Integer> v=new ArrayList<>(set);
        double s=0;

        for(int n:v)s+=individualFailScore6(m,n);

        // Coincidência de falhas em conjunto reforça a escolha.
        for(int i=0;i<v.size();i++){
            for(int j=i+1;j<v.size();j++){
                s+=coFailScore6(m,v.get(i),v.get(j));
            }
        }

        return s;
    }

    static int[] chooseFailFromBorder6(Model m,int[] border,int failCount){
        if(failCount<=0)return new int[0];

        ArrayList<Integer> ranked=new ArrayList<>();
        for(int n:border)ranked.add(n);

        ranked.sort((a,b)->Double.compare(
                individualFailScore6(m,b),
                individualFailScore6(m,a)
        ));

        LinkedHashSet<Integer> chosen=new LinkedHashSet<>();
        for(int i=0;i<failCount;i++)chosen.add(ranked.get(i));

        double best=failSetScore6(m,chosen);

        // Refina a combinação por trocas, sempre mantendo a quantidade definida.
        for(int round=0;round<3;round++){
            int bestOut=-1,bestIn=-1;
            double roundBest=best;

            ArrayList<Integer> inside=new ArrayList<>(chosen);
            ArrayList<Integer> outside=new ArrayList<>();
            for(int n:border)if(!chosen.contains(n))outside.add(n);

            for(int out:inside){
                for(int add:outside){
                    LinkedHashSet<Integer> trial=new LinkedHashSet<>(chosen);
                    trial.remove(out);
                    trial.add(add);

                    double sc=failSetScore6(m,trial);
                    if(sc>roundBest+0.0001){
                        roundBest=sc;
                        bestOut=out;
                        bestIn=add;
                    }
                }
            }

            if(bestOut<0)break;

            chosen.remove(bestOut);
            chosen.add(bestIn);
            best=roundBest;
        }

        int[] out=new int[chosen.size()];
        int k=0;
        for(int n:chosen)out[k++]=n;
        Arrays.sort(out);
        return out;
    }

    static int[] complementInsideBorder6(int[] border,int[] fail){
        HashSet<Integer> bad=new HashSet<>();
        for(int n:fail)bad.add(n);

        ArrayList<Integer> out=new ArrayList<>();
        for(int n:border)if(!bad.contains(n))out.add(n);

        int[] a=new int[out.size()];
        for(int i=0;i<out.size();i++)a[i]=out.get(i);
        Arrays.sort(a);
        return a;
    }

    static int countGroup6(int[] nums,int group){
        int c=0;
        for(int n:nums){
            if(group==0 && isPureEven6(n))c++;
            else if(group==1 && isPureOdd6(n))c++;
            else if(group==2 && isPrimeFibGroup6(n))c++;
        }
        return c;
    }

    static int intersectionCount6(int[] a,int[] b){
        int c=0;
        for(int n:a)if(inArray6(b,n))c++;
        return c;
    }

    public static Module6Result module6BordersGroups(Model m,Progress progress){
        ArrayList<BorderStudy> studies=new ArrayList<>();
        TreeSet<Integer> gameSet=new TreeSet<>();

        for(int bi=0;bi<5;bi++){
            if(progress!=null){
                progress.onProgress(
                    "Módulo 6: Borda "+(bi+1)+" / 5 — classificando "+
                    BORDERS[bi].length+" dezenas..."
                );
            }

            int[] border=BORDERS[bi];
            int[] fail=chooseFailFromBorder6(m,border,BORDER_FAIL_COUNTS[bi]);
            int[] draw=complementInsideBorder6(border,fail);

            if(draw.length!=BORDER_DRAW_COUNTS[bi]){
                throw new IllegalStateException(
                    "Borda "+(bi+1)+": esperado "+BORDER_DRAW_COUNTS[bi]+
                    " para sortear, encontrado "+draw.length
                );
            }

            for(int n:draw)gameSet.add(n);

            int currentFail80=intersectionCount6(border,m.fail80);

            int pureEven=countGroup6(border,0);
            int pureOdd=countGroup6(border,1);
            int primeFib=countGroup6(border,2);

            ArrayList<Integer> bf=new ArrayList<>();
            for(int n:border)if(inArray6(m.fail80,n))bf.add(n);
            int[] borderFail80=new int[bf.size()];
            for(int i=0;i<bf.size();i++)borderFail80[i]=bf.get(i);

            BorderStudy bs=new BorderStudy(
                bi+1,border.length,draw.length,fail.length,currentFail80,
                pureEven,pureOdd,primeFib,
                countGroup6(borderFail80,0),
                countGroup6(borderFail80,1),
                countGroup6(borderFail80,2),
                draw,fail
            );

            studies.add(bs);
        }

        if(gameSet.size()!=50){
            throw new IllegalStateException(
                "Módulo 6: jogo final deveria ter 50 dezenas, encontrou "+gameSet.size()
            );
        }

        int[] game=new int[50];
        int k=0;
        for(int n:gameSet)game[k++]=n;

        int[] mirror=mirrorOf50(game);

        StringBuilder r=new StringBuilder();
        r.append("MÓDULO 6 — BORDAS + 80 FALHAS + GRUPOS\n")
         .append("Foco principal: 80 falhas do último resultado.\n")
         .append("Grupos Primo/Fibonacci, Puro Par, Puro Ímpar e guias históricos entram como consulta de score.\n\n");

        r.append("80 FALHAS ATUAIS — DISTRIBUIÇÃO GLOBAL\n")
         .append("Primo/Fibonacci: ").append(countGroup6(m.fail80,2)).append("\n")
         .append("Puro Par: ").append(countGroup6(m.fail80,0)).append("\n")
         .append("Puro Ímpar: ").append(countGroup6(m.fail80,1)).append("\n\n");

        for(BorderStudy b:studies){
            r.append("BORDA ").append(b.index)
             .append(" — ").append(b.total).append(" dezenas\n")
             .append("Grupos no universo da borda: Primo/Fibonacci=").append(b.primeFib)
             .append(" • Puro Par=").append(b.pureEven)
             .append(" • Puro Ímpar=").append(b.pureOdd).append("\n")
             .append("Dentro das 80 falhas: ").append(b.currentFail80)
             .append(" • PF=").append(b.fail80PrimeFib)
             .append(" • Par=").append(b.fail80Even)
             .append(" • Ímpar=").append(b.fail80Odd).append("\n")
             .append("Previstas para SORTEAR (").append(b.drawCount).append("): ")
             .append(display50(b.predictedDraw)).append("\n")
             .append("Previstas para FALHAR (").append(b.failCount).append("): ")
             .append(b.predictedFail.length==0?"nenhuma":display50(b.predictedFail))
             .append("\n\n");
        }

        r.append("JOGO FINAL — 50 PARA SORTEAR\n")
         .append(display50(game)).append("\n\n")
         .append("ESPELHO — 50 COMPLEMENTARES\n")
         .append(display50(mirror)).append("\n\n")
         .append("Divisão fixa das bordas: B1 16/20 • B2 10/18 • B3 10/10 • B4 10/2 • B5 4/0.\n")
         .append("Estudo estatístico histórico; não garante premiação futura.");

        return new Module6Result(game,mirror,studies,r.toString());
    }

}

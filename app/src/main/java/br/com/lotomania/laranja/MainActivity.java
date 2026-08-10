package br.com.lotomania.laranja;

import android.app.*;
import android.os.*;
import android.content.*;
import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.provider.MediaStore;
import android.view.*;
import android.widget.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    static final int ORANGE=Color.rgb(245,158,11);
    static final int DARK=Color.rgb(198,106,0);
    static final int TEXT=Color.rgb(32,33,36);

    final ExecutorService executor=Executors.newSingleThreadExecutor();

    LinearLayout root,content,results;
    TextView status,lastInfo;
    LotoManiaEngine.Model model;

    int[] lastGeneratedGame;
    String lastPdfTitle="LOTOMANIA";
    String lastPdfStudy="";

    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().setStatusBarColor(DARK);
        build();
    }

    @Override protected void onDestroy(){
        super.onDestroy();
        executor.shutdownNow();
    }

    void build(){
        ScrollView sc=new ScrollView(this);
        root=vbox();
        root.setPadding(dp(16),dp(12),dp(16),dp(40));
        sc.addView(root);

        LinearLayout head=vbox();
        head.setPadding(dp(18),dp(16),dp(18),dp(16));
        head.setBackgroundColor(ORANGE);
        head.addView(text("☘  LOTOMANIA LARANJA",29,true,Color.WHITE));
        head.addView(text("6 módulos • todos geram jogo + volante PDF",15,false,Color.WHITE));
        root.addView(head);

        title("BASE DE RESULTADOS");

        Button load=button("SELECIONAR TXT DA LOTOMANIA");
        root.addView(load,new LinearLayout.LayoutParams(-1,dp(62)));

        status=text("Carregue o TXT com os concursos.",15,false,TEXT);
        status.setPadding(0,dp(8),0,dp(6));
        root.addView(status);

        lastInfo=text("Último resultado: —",14,true,TEXT);
        root.addView(lastInfo);

        title("ESCOLHA O MÓDULO");

        Button m1=button("MÓDULO 1 — 4.950 DUPLAS");
        Button m2=button("MÓDULO 2 — DUAS 16 DAS 80 + 18 DAS 20");
        Button m3=button("MÓDULO 3 — 24.040.016 TIJOLINHOS");
        Button m4=button("MÓDULO 4 — NÚCLEOS HISTÓRICOS DE 10");
        Button m5=button("MÓDULO 5 — CAMPEÃO DUPLO: JOGO + ESPELHO — M5 FIX 2");

        root.addView(m1,new LinearLayout.LayoutParams(-1,dp(62)));
        root.addView(m2,new LinearLayout.LayoutParams(-1,dp(66)));
        root.addView(m3,new LinearLayout.LayoutParams(-1,dp(66)));
        root.addView(m4,new LinearLayout.LayoutParams(-1,dp(66)));
        root.addView(m5,new LinearLayout.LayoutParams(-1,dp(70)));

        content=vbox();
        root.addView(content);

        load.setOnClickListener(v->pickTxt());
        m1.setOnClickListener(v->showM1());
        m2.setOnClickListener(v->showM2());
        m3.setOnClickListener(v->showM3());
        m4.setOnClickListener(v->showM4());
        m5.setOnClickListener(v->showM5());
        m6.setOnClickListener(v->showM6());

        showM1();
        setContentView(sc);
    }

    void showM1(){
        content.removeAllViews();
        sub("MÓDULO 1 — DUPLAS");

        content.addView(text(
                "Ranqueia as 4.950 duplas e usa o consenso das melhores duplas + tendência individual para montar um jogo final de 50 dezenas.",
                15,false,TEXT
        ));

        Button run=button("ANALISAR DUPLAS E GERAR JOGO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(66)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();

            executor.submit(()->{
                try{
                    List<LotoManiaEngine.PairStat> ps=LotoManiaEngine.rankAllPairs(model);
                    int[] game=LotoManiaEngine.buildGame50FromPairs(model,ps);

                    StringBuilder study=new StringBuilder();
                    study.append("TOP DUPLAS\n");
                    for(int i=0;i<Math.min(20,ps.size());i++){
                        LotoManiaEngine.PairStat p=ps.get(i);
                        study.append(i+1).append("º ")
                             .append(fmtNum(p.a)).append("-").append(fmtNum(p.b))
                             .append(" hist=").append(p.together)
                             .append(" rec=").append(p.recentTogether)
                             .append(" gap=").append(p.gap)
                             .append("\n");
                    }

                    runOnUiThread(()->{
                        results.addView(text(study.toString(),14,false,TEXT));
                        showFinalGame("JOGO FINAL — MÓDULO 1 DUPLAS",game,study.toString());
                        run.setEnabled(true);
                        status.setText("Módulo 1 concluído: jogo gerado.");
                    });
                }catch(Exception e){
                    fail(run,e);
                }
            });
        });
    }

    void showM2(){
        content.removeAllViews();
        sub("MÓDULO 2 — DUAS 16 DAS 80 + MELHOR 18 DAS 20");

        content.addView(text(
                "Procura duas candidatas fortes de 16 dentro das 80 falhas, formando 32 dezenas. Depois testa todas as 190 combinações de 18 dentro das 20 do último resultado. Final: 32 + 18 = 50.",
                15,false,TEXT
        ));

        Button run=button("GERAR 32 DAS FALHAS + 18 DO RESULTADO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(68)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();

            executor.submit(()->{
                try{
                    List<LotoManiaEngine.CoreCandidate> r16=
                            LotoManiaEngine.rankFail16(model,50);

                    int[][] two=
                            LotoManiaEngine.chooseTwo16(model,r16);

                    List<LotoManiaEngine.CoreCandidate> r18=
                            LotoManiaEngine.rankLastResultCores(
                                    model,18,1,this::post
                            );

                    int[] eighteen=r18.get(0).nums;
                    int[] game=LotoManiaEngine.merge32Plus18(two,eighteen);

                    String study=
                            "CAMPEÃ 16 Nº 1\n"+fmt(two[0])+
                            "\n\nCAMPEÃ 16 Nº 2\n"+fmt(two[1])+
                            "\n\n32 DAS 80 FALHAS\n"+fmtConcat(two[0],two[1])+
                            "\n\nMELHOR 18 DAS 20\n"+fmt(eighteen);

                    runOnUiThread(()->{
                        results.addView(text(study,15,true,TEXT));
                        showFinalGame("JOGO FINAL — MÓDULO 2 32+18",game,study);
                        run.setEnabled(true);
                        status.setText("Módulo 2 concluído: 32 + 18 = 50.");
                    });

                }catch(Exception e){
                    fail(run,e);
                }
            });
        });
    }

    void showM3(){
        content.removeAllViews();
        sub("MÓDULO 3 — TIJOLINHOS DE 5 DAS 80 FALHAS");

        content.addView(text(
                "Varre todos os 24.040.016 tijolinhos de 5 das 80 falhas em streaming. Mantém apenas o ranking dos melhores e monta o jogo final pelo consenso.",
                15,false,TEXT
        ));

        Button run=button("VARRER TIJOLINHOS E GERAR JOGO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(68)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();

            executor.submit(()->{
                try{
                    post("Iniciando 24.040.016 tijolinhos...");

                    List<LotoManiaEngine.Block5> top=
                            LotoManiaEngine.scanAllBlocks5(
                                    model,100,this::post
                            );

                    int[] game=
                            LotoManiaEngine.buildGame50FromBlocks(model,top);

                    StringBuilder study=new StringBuilder();
                    study.append("TOP TIJOLINHOS\n");

                    for(int i=0;i<Math.min(20,top.size());i++){
                        LotoManiaEngine.Block5 b=top.get(i);
                        study.append(i+1).append("º ")
                             .append(fmt(b.nums))
                             .append(" 5/5=").append(b.hit5)
                             .append(" 4/5=").append(b.hit4)
                             .append(" 3/5=").append(b.hit3)
                             .append("\n");
                    }

                    runOnUiThread(()->{
                        results.addView(text(study.toString(),14,false,TEXT));
                        showFinalGame("JOGO FINAL — MÓDULO 3 TIJOLINHOS",game,study.toString());
                        run.setEnabled(true);
                        status.setText("Módulo 3 concluído: jogo gerado.");
                    });

                }catch(Exception e){
                    fail(run,e);
                }
            });
        });
    }

    void showM4(){
        content.removeAllViews();
        sub("MÓDULO 4 — NÚCLEOS HISTÓRICOS DE 10");

        content.addView(text(
                "Cruza resultados de 20, guarda as interseções exatas de 10, mede repetição e evolução nos últimos 5 concursos. Depois cria grupos 4 das 80 falhas + 1 das 20 e monta o jogo final.",
                15,false,TEXT
        ));

        Button run=button("ANALISAR NÚCLEOS 10, GERAR 4+1 E JOGO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(70)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();

            executor.submit(()->{
                try{
                    List<LotoManiaEngine.RepeatedTen> cores=
                            LotoManiaEngine.repeatedTenCores(
                                    model,100,this::post
                            );

                    List<LotoManiaEngine.Block5> mixed=
                            LotoManiaEngine.mixed4Plus1(
                                    model,cores,50
                            );

                    int[] game;

                    if(mixed.isEmpty()){
                        // Mesmo se não houver 4+1 suficiente, o módulo entrega jogo.
                        List<LotoManiaEngine.PairStat> pairs=
                                LotoManiaEngine.rankAllPairs(model);
                        game=LotoManiaEngine.buildGame50FromPairs(model,pairs);
                    }else{
                        game=LotoManiaEngine.buildGame50FromMixed(model,mixed);
                    }

                    StringBuilder study=new StringBuilder();
                    study.append("TOP NÚCLEOS DE 10\n");

                    for(int i=0;i<Math.min(15,cores.size());i++){
                        LotoManiaEngine.RepeatedTen r=cores.get(i);

                        study.append(i+1).append("º ")
                             .append(fmt(r.nums))
                             .append(" rep=").append(r.occurrences)
                             .append(" ult5=").append(Arrays.toString(r.recent5))
                             .append(" tend=")
                             .append(String.format(Locale.US,"%.2f",r.trend))
                             .append("\n");
                    }

                    study.append("\nTOP GRUPOS 4+1\n");

                    for(int i=0;i<Math.min(15,mixed.size());i++){
                        study.append(i+1).append("º ")
                             .append(fmt(mixed.get(i).nums))
                             .append("\n");
                    }

                    runOnUiThread(()->{
                        results.addView(text(study.toString(),14,false,TEXT));
                        showFinalGame("JOGO FINAL — MÓDULO 4 NÚCLEOS 10",game,study.toString());
                        run.setEnabled(true);
                        status.setText("Módulo 4 concluído: jogo gerado.");
                    });

                }catch(Exception e){
                    fail(run,e);
                }
            });
        });
    }


    void showM5(){
        content.removeAllViews();
        sub("MÓDULO 5 — CAMPEÃO DUPLO: JOGO + ESPELHO");

        content.addView(text(
                "Monta 50 dezenas fortes sem abandonar as outras 50. O jogo e o espelho são avaliados separadamente no histórico e na fase recente. O motor privilegia o lado mais fraco, penaliza desequilíbrio e mantém 5 dezenas de cada lado em cada linha.",
                15,false,TEXT
        ));
        content.addView(text("VERSÃO DO MOTOR: M5 FIX 2 — montagem segura 50 + 50",13,true,DARK));

        Button run=button("MONTAR JOGO CAMPEÃO + ESPELHO CAMPEÃO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(72)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();
            status.setText("Módulo 5: procurando uma divisão forte dos dois lados...");

            executor.submit(()->{
                try{
                    LotoManiaEngine.DualScore r=
                            LotoManiaEngine.module5DualChampion(
                                    model,this::post
                            );

                    runOnUiThread(()->{
                        results.addView(text(r.report,14,false,TEXT));

                        TextView a=text(
                                "\nJOGO CAMPEÃO — MÓDULO 5\n\n"+fmt(r.game),
                                18,true,DARK
                        );
                        a.setPadding(0,dp(12),0,dp(6));
                        results.addView(a);
                        results.addView(buildMiniVolante(r.game));

                        TextView b=text(
                                "\nESPELHO CAMPEÃO — MÓDULO 5\n\n"+fmt(r.mirror),
                                18,true,DARK
                        );
                        b.setPadding(0,dp(12),0,dp(6));
                        results.addView(b);
                        results.addView(buildMiniVolante(r.mirror));

                        Button pdf=button("SALVAR PDF — JOGO + ESPELHO + ESTUDO");
                        results.addView(pdf,new LinearLayout.LayoutParams(-1,dp(66)));
                        pdf.setOnClickListener(v2->saveDualPdf(r));

                        run.setEnabled(true);
                        status.setText(
                                "Módulo 5 concluído. Equilíbrio jogo/espelho: "+
                                String.format(Locale.US,"%.1f%%",r.balanceScore)
                        );
                    });

                }catch(Exception e){
                    runOnUiThread(()->{
                        String where="";
                        StackTraceElement[] st=e.getStackTrace();
                        if(st!=null&&st.length>0)where=" • "+st[0].getClassName()+":"+st[0].getLineNumber();
                        status.setText("M5 FIX2 ERRO: "+e.getMessage()+where);
                        run.setEnabled(true);
                    });
                }
            });
        });
    }

    void saveDualPdf(LotoManiaEngine.DualScore r){
        try{
            PdfDocument doc=new PdfDocument();

            // Página 1 — jogo principal
            PdfDocument.PageInfo info1=
                    new PdfDocument.PageInfo.Builder(595,842,1).create();
            PdfDocument.Page page1=doc.startPage(info1);
            Canvas c1=page1.getCanvas();
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);

            p.setColor(ORANGE);
            c1.drawRect(0,0,595,92,p);
            p.setColor(Color.WHITE);
            p.setTextSize(23);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c1.drawText("☘ LOTOMANIA LARANJA",30,40,p);
            p.setTextSize(13);
            c1.drawText("MÓDULO 5 — JOGO CAMPEÃO",30,68,p);

            drawPdfVolante(c1,r.game,30,110);

            p.setColor(DARK);
            p.setTextSize(15);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c1.drawText("JOGO CAMPEÃO",30,510,p);

            p.setColor(TEXT);
            p.setTextSize(9);
            p.setTypeface(Typeface.DEFAULT);
            drawWrappedText(
                    c1,
                    "Score do jogo: "+String.format(Locale.US,"%.2f",r.gameScore)+
                    "\nMelhor pontuação histórica: "+r.gameBest+
                    "\nConcursos com 16 ou mais: "+r.game16plus+
                    "\nÍndice de equilíbrio jogo/espelho: "+
                    String.format(Locale.US,"%.1f%%",r.balanceScore)+
                    "\n\n"+r.report,
                    30,530,535,12,23,p
            );
            doc.finishPage(page1);

            // Página 2 — espelho
            PdfDocument.PageInfo info2=
                    new PdfDocument.PageInfo.Builder(595,842,2).create();
            PdfDocument.Page page2=doc.startPage(info2);
            Canvas c2=page2.getCanvas();

            p.setColor(ORANGE);
            c2.drawRect(0,0,595,92,p);
            p.setColor(Color.WHITE);
            p.setTextSize(23);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c2.drawText("☘ LOTOMANIA LARANJA",30,40,p);
            p.setTextSize(13);
            c2.drawText("MÓDULO 5 — ESPELHO CAMPEÃO",30,68,p);

            drawPdfVolante(c2,r.mirror,30,110);

            p.setColor(DARK);
            p.setTextSize(15);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c2.drawText("ESPELHO CAMPEÃO",30,510,p);

            p.setColor(TEXT);
            p.setTextSize(9);
            p.setTypeface(Typeface.DEFAULT);
            drawWrappedText(
                    c2,
                    "Score do espelho: "+String.format(Locale.US,"%.2f",r.mirrorScore)+
                    "\nMelhor pontuação histórica: "+r.mirrorBest+
                    "\nConcursos com 16 ou mais: "+r.mirror16plus+
                    "\nÍndice de equilíbrio jogo/espelho: "+
                    String.format(Locale.US,"%.1f%%",r.balanceScore)+
                    "\n\nO espelho não é resto: ele foi pontuado junto com o jogo principal.",
                    30,530,535,12,23,p
            );
            doc.finishPage(page2);

            String fileName=
                    "LOTOMANIA_MODULO_5_JOGO_ESPELHO_"+
                    System.currentTimeMillis()+".pdf";

            OutputStream out;

            if(Build.VERSION.SDK_INT>=29){
                ContentValues values=new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME,fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");
                values.put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "Download/LOTOMANIA_PDF"
                );

                Uri uri=getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                );

                if(uri==null)throw new IOException("Não foi possível criar o PDF.");
                out=getContentResolver().openOutputStream(uri);

            }else{
                File dir=new File(
                        getExternalFilesDir(null),
                        "LOTOMANIA_PDF"
                );
                if(!dir.exists())dir.mkdirs();
                out=new FileOutputStream(new File(dir,fileName));
            }

            if(out==null)throw new IOException("Saída do PDF indisponível.");

            doc.writeTo(out);
            out.close();
            doc.close();

            toast("PDF do jogo + espelho salvo.");
            status.setText("PDF salvo: "+fileName);

        }catch(Exception e){
            status.setText("Erro no PDF do Módulo 5: "+e.getMessage());
            toast("Erro no PDF.");
        }
    }


    void showM6(){
        content.removeAllViews();
        sub("MÓDULO 6 — BORDAS + 80 FALHAS + GRUPOS");

        content.addView(text(
                "Memoriza as 5 bordas da Lotomania. O foco são as 80 falhas do último resultado; Puro Par, Puro Ímpar, Primo/Fibonacci e os grupos históricos de falha servem como consulta. O motor separa cada borda entre dezenas para sortear e para falhar e fecha exatamente 50 dezenas.",
                15,false,TEXT
        ));

        content.addView(text(
                "B1: 36 → 16 sorteiam / 20 falham\n"+
                "B2: 28 → 10 sorteiam / 18 falham\n"+
                "B3: 20 → 10 sorteiam / 10 falham\n"+
                "B4: 12 → 10 sorteiam / 2 falham\n"+
                "B5: 4 → 4 sorteiam / 0 falham",
                14,true,DARK
        ));

        Button run=button("ANALISAR 5 BORDAS E GERAR JOGO + ESPELHO");
        content.addView(run,new LinearLayout.LayoutParams(-1,dp(74)));

        results=vbox();
        content.addView(results);

        run.setOnClickListener(v->{
            if(!ready())return;
            run.setEnabled(false);
            results.removeAllViews();
            status.setText("Módulo 6: iniciando estudo das bordas...");

            executor.submit(()->{
                try{
                    LotoManiaEngine.Module6Result r=
                            LotoManiaEngine.module6BordersGroups(
                                    model,this::post
                            );

                    runOnUiThread(()->{
                        results.addView(text(r.report,13,false,TEXT));

                        TextView a=text(
                                "\nJOGO FINAL — MÓDULO 6\n\n"+fmt(r.game),
                                18,true,DARK
                        );
                        results.addView(a);
                        results.addView(buildMiniVolante(r.game));

                        TextView b=text(
                                "\nESPELHO — MÓDULO 6\n\n"+fmt(r.mirror),
                                18,true,DARK
                        );
                        results.addView(b);
                        results.addView(buildMiniVolante(r.mirror));

                        Button pdf=button("SALVAR PDF — JOGO + ESPELHO + ESTUDO");
                        results.addView(pdf,new LinearLayout.LayoutParams(-1,dp(68)));
                        pdf.setOnClickListener(v2->saveModule6Pdf(r));

                        run.setEnabled(true);
                        status.setText("Módulo 6 concluído: 5 bordas analisadas e jogo 50+50 gerado.");
                    });

                }catch(Exception e){
                    fail(run,e);
                }
            });
        });
    }

    void saveModule6Pdf(LotoManiaEngine.Module6Result r){
        try{
            PdfDocument doc=new PdfDocument();
            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);

            // Página 1 — jogo
            PdfDocument.PageInfo i1=
                    new PdfDocument.PageInfo.Builder(595,842,1).create();
            PdfDocument.Page pg1=doc.startPage(i1);
            Canvas c1=pg1.getCanvas();

            p.setColor(ORANGE);
            c1.drawRect(0,0,595,92,p);
            p.setColor(Color.WHITE);
            p.setTextSize(23);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c1.drawText("☘ LOTOMANIA LARANJA",30,40,p);
            p.setTextSize(13);
            c1.drawText("MÓDULO 6 — JOGO DAS BORDAS",30,68,p);

            drawPdfVolante(c1,r.game,30,110);

            p.setColor(DARK);
            p.setTextSize(15);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c1.drawText("JOGO FINAL — 50 PARA SORTEAR",30,510,p);

            p.setColor(TEXT);
            p.setTextSize(9);
            p.setTypeface(Typeface.DEFAULT);
            drawWrappedText(
                    c1,
                    "B1 16 • B2 10 • B3 10 • B4 10 • B5 4\n\n"+fmt(r.game),
                    30,530,535,12,22,p
            );

            doc.finishPage(pg1);

            // Página 2 — espelho
            PdfDocument.PageInfo i2=
                    new PdfDocument.PageInfo.Builder(595,842,2).create();
            PdfDocument.Page pg2=doc.startPage(i2);
            Canvas c2=pg2.getCanvas();

            p.setColor(ORANGE);
            c2.drawRect(0,0,595,92,p);
            p.setColor(Color.WHITE);
            p.setTextSize(23);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c2.drawText("☘ LOTOMANIA LARANJA",30,40,p);
            p.setTextSize(13);
            c2.drawText("MÓDULO 6 — ESPELHO DAS BORDAS",30,68,p);

            drawPdfVolante(c2,r.mirror,30,110);

            p.setColor(DARK);
            p.setTextSize(15);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c2.drawText("ESPELHO — 50 COMPLEMENTARES",30,510,p);

            p.setColor(TEXT);
            p.setTextSize(9);
            p.setTypeface(Typeface.DEFAULT);
            drawWrappedText(
                    c2,
                    fmt(r.mirror),
                    30,530,535,12,22,p
            );

            doc.finishPage(pg2);

            // Página 3 — estudo completo
            PdfDocument.PageInfo i3=
                    new PdfDocument.PageInfo.Builder(595,842,3).create();
            PdfDocument.Page pg3=doc.startPage(i3);
            Canvas c3=pg3.getCanvas();

            p.setColor(ORANGE);
            c3.drawRect(0,0,595,82,p);
            p.setColor(Color.WHITE);
            p.setTextSize(22);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c3.drawText("MÓDULO 6 — RELATÓRIO DO ESTUDO",30,45,p);

            p.setColor(TEXT);
            p.setTextSize(8);
            p.setTypeface(Typeface.DEFAULT);
            drawWrappedText(
                    c3,
                    r.report,
                    28,105,540,10,69,p
            );

            doc.finishPage(pg3);

            String fileName=
                    "LOTOMANIA_MODULO_6_BORDAS_ESTUDO_"+
                    System.currentTimeMillis()+".pdf";

            OutputStream out;

            if(Build.VERSION.SDK_INT>=29){
                ContentValues values=new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME,fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");
                values.put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "Download/LOTOMANIA_PDF"
                );

                Uri uri=getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                );

                if(uri==null)throw new IOException("Não foi possível criar o PDF.");
                out=getContentResolver().openOutputStream(uri);

            }else{
                File dir=new File(
                        getExternalFilesDir(null),
                        "LOTOMANIA_PDF"
                );
                if(!dir.exists())dir.mkdirs();
                out=new FileOutputStream(new File(dir,fileName));
            }

            if(out==null)throw new IOException("Saída do PDF indisponível.");

            doc.writeTo(out);
            out.close();
            doc.close();

            toast("PDF do Módulo 6 salvo: jogo + espelho + estudo.");
            status.setText("PDF salvo: "+fileName);

        }catch(Exception e){
            status.setText("Erro no PDF do Módulo 6: "+e.getMessage());
            toast("Erro no PDF.");
        }
    }

    void showFinalGame(String title,int[] game,String study){
        lastGeneratedGame=game.clone();
        lastPdfTitle=title;
        lastPdfStudy=study;

        TextView g=text(
                "\n"+title+"\n\n"+fmt(game),
                19,true,DARK
        );

        g.setPadding(0,dp(14),0,dp(10));
        results.addView(g);

        results.addView(buildMiniVolante(game));

        Button pdf=button("SALVAR VOLANTE PDF COLORIDO");
        results.addView(pdf,new LinearLayout.LayoutParams(-1,dp(64)));

        pdf.setOnClickListener(v->savePdf());
    }

    View buildMiniVolante(int[] game){
        GridLayout grid=new GridLayout(this);
        grid.setColumnCount(10);
        grid.setPadding(0,dp(10),0,dp(12));

        boolean[] selected=new boolean[101];
        for(int n:game)selected[n]=true;

        for(int row=0;row<10;row++){
            for(int col=0;col<10;col++){
                int n=row*10+col+1;

                TextView t=text(
                        fmtNum(n),
                        12,true,
                        selected[n]?Color.WHITE:TEXT
                );

                t.setGravity(Gravity.CENTER);
                t.setPadding(dp(3),dp(7),dp(3),dp(7));
                t.setBackgroundColor(selected[n]?ORANGE:Color.rgb(240,240,240));

                GridLayout.LayoutParams lp=new GridLayout.LayoutParams();
                lp.width=0;
                lp.height=dp(36);
                lp.columnSpec=GridLayout.spec(col,1f);
                lp.setMargins(dp(1),dp(1),dp(1),dp(1));

                grid.addView(t,lp);
            }
        }

        return grid;
    }

    void savePdf(){
        if(lastGeneratedGame==null){
            toast("Gere primeiro o jogo.");
            return;
        }

        try{
            PdfDocument doc=new PdfDocument();

            PdfDocument.PageInfo info=
                    new PdfDocument.PageInfo.Builder(
                            595,842,1
                    ).create();

            PdfDocument.Page page=doc.startPage(info);
            Canvas c=page.getCanvas();

            Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);

            p.setColor(ORANGE);
            c.drawRect(0,0,595,92,p);

            p.setColor(Color.WHITE);
            p.setTextSize(24);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c.drawText("☘ LOTOMANIA LARANJA",32,42,p);

            p.setTextSize(13);
            c.drawText(lastPdfTitle,32,70,p);

            drawPdfVolante(c,lastGeneratedGame,30,115);

            p.setColor(DARK);
            p.setTextSize(16);
            p.setTypeface(Typeface.create(Typeface.DEFAULT,Typeface.BOLD));
            c.drawText("ESTUDO DO MÓDULO",30,545,p);

            p.setColor(TEXT);
            p.setTextSize(9);
            p.setTypeface(Typeface.DEFAULT);

            drawWrappedText(
                    c,
                    lastPdfStudy,
                    30,565,
                    535,
                    12,
                    20,
                    p
            );

            doc.finishPage(page);

            String safe=
                    lastPdfTitle
                    .replaceAll("[^A-Za-z0-9]+","_");

            String fileName=
                    safe+"_"+System.currentTimeMillis()+".pdf";

            OutputStream out;

            if(Build.VERSION.SDK_INT>=29){
                ContentValues values=new ContentValues();
                values.put(MediaStore.MediaColumns.DISPLAY_NAME,fileName);
                values.put(MediaStore.MediaColumns.MIME_TYPE,"application/pdf");
                values.put(
                        MediaStore.MediaColumns.RELATIVE_PATH,
                        "Download/LOTOMANIA_PDF"
                );

                Uri uri=getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                        values
                );

                if(uri==null)throw new IOException("Não foi possível criar o PDF.");

                out=getContentResolver().openOutputStream(uri);
            }else{
                File dir=new File(
                        getExternalFilesDir(null),
                        "LOTOMANIA_PDF"
                );

                if(!dir.exists())dir.mkdirs();

                out=new FileOutputStream(
                        new File(dir,fileName)
                );
            }

            if(out==null)throw new IOException("Saída do PDF indisponível.");

            doc.writeTo(out);
            out.close();
            doc.close();

            toast("PDF salvo em Downloads/LOTOMANIA_PDF");
            status.setText("PDF salvo: "+fileName);

        }catch(Exception e){
            status.setText("Erro ao salvar PDF: "+e.getMessage());
            toast("Erro no PDF.");
        }
    }

    void drawPdfVolante(Canvas c,int[] game,float x,float y){
        boolean[] selected=new boolean[101];
        for(int n:game)selected[n]=true;

        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);

        float cell=51;
        float h=36;

        for(int row=0;row<10;row++){
            for(int col=0;col<10;col++){
                int n=row*10+col+1;

                float left=x+col*cell;
                float top=y+row*h;

                p.setColor(
                        selected[n]
                        ?ORANGE
                        :Color.rgb(238,238,238)
                );

                c.drawRoundRect(
                        left,top,
                        left+46,top+30,
                        7,7,p
                );

                p.setColor(
                        selected[n]
                        ?Color.WHITE
                        :TEXT
                );

                p.setTextSize(12);
                p.setTypeface(
                        Typeface.create(
                                Typeface.DEFAULT,
                                Typeface.BOLD
                        )
                );

                String s=fmtNum(n);
                float w=p.measureText(s);

                c.drawText(
                        s,
                        left+(46-w)/2,
                        top+20,
                        p
                );
            }
        }

        p.setColor(DARK);
        p.setTextSize(12);
        c.drawText(
                "50 dezenas marcadas em laranja",
                x,y+380,p
        );
    }

    void drawWrappedText(
            Canvas c,
            String text,
            float x,float y,
            float maxWidth,
            float lineHeight,
            int maxLines,
            Paint p
    ){
        String normalized=
                text.replace("\r","");

        ArrayList<String> lines=new ArrayList<>();

        for(String paragraph:normalized.split("\n")){
            if(paragraph.trim().isEmpty()){
                lines.add("");
                continue;
            }

            StringBuilder line=new StringBuilder();

            for(String word:paragraph.split("\\s+")){
                String test=
                        line.length()==0
                        ?word
                        :line+" "+word;

                if(p.measureText(test)>maxWidth){
                    lines.add(line.toString());
                    line=new StringBuilder(word);
                }else{
                    line=new StringBuilder(test);
                }
            }

            if(line.length()>0)lines.add(line.toString());
        }

        int count=Math.min(maxLines,lines.size());

        for(int i=0;i<count;i++){
            c.drawText(lines.get(i),x,y+i*lineHeight,p);
        }

        if(lines.size()>maxLines){
            c.drawText(
                    "... estudo continua na tela do aplicativo",
                    x,y+count*lineHeight,p
            );
        }
    }

    void pickTxt(){
        Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("text/*");
        startActivityForResult(i,1001);
    }

    @Override protected void onActivityResult(int req,int res,Intent data){
        super.onActivityResult(req,res,data);

        if(req==1001&&res==RESULT_OK&&data!=null){
            loadTxt(data.getData());
        }
    }

    void loadTxt(Uri uri){
        status.setText("Carregando base...");

        executor.submit(()->{
            ArrayList<int[]> h=new ArrayList<>();

            try(BufferedReader br=
                    new BufferedReader(
                            new InputStreamReader(
                                    getContentResolver().openInputStream(uri),
                                    StandardCharsets.UTF_8
                            )
                    )){

                String line;

                while((line=br.readLine())!=null){
                    int[] d=LotoManiaEngine.parseDrawLine(line);
                    if(d!=null)h.add(d);
                }

                if(h.size()<10){
                    throw new Exception("Poucos concursos válidos");
                }

                LotoManiaEngine.Model mm=
                        new LotoManiaEngine.Model(h);

                model=mm;

                runOnUiThread(()->{
                    status.setText(
                            "Base carregada: "+
                            h.size()+
                            " concursos."
                    );

                    lastInfo.setText(
                            "Último resultado: "+
                            fmt(mm.last)+
                            "\n80 falhas identificadas."
                    );
                });

            }catch(Exception e){
                runOnUiThread(
                        ()->status.setText(
                                "Erro: "+e.getMessage()
                        )
                );
            }
        });
    }

    void fail(Button run,Exception e){
        runOnUiThread(()->{
            status.setText("Erro: "+e.getMessage());
            run.setEnabled(true);
        });
    }

    boolean ready(){
        if(model==null){
            toast("Carregue primeiro o TXT.");
            return false;
        }
        return true;
    }

    void post(String s){
        runOnUiThread(()->status.setText(s));
    }

    String fmtNum(int n){
        return LotoManiaEngine.display(n);
    }

    String fmt(int[] a){
        StringBuilder s=new StringBuilder();

        for(int n:a){
            if(s.length()>0)s.append(' ');
            s.append(fmtNum(n));
        }

        return s.toString();
    }

    String fmtConcat(int[] a,int[] b){
        int[] x=new int[a.length+b.length];
        System.arraycopy(a,0,x,0,a.length);
        System.arraycopy(b,0,x,a.length,b.length);
        Arrays.sort(x);
        return fmt(x);
    }

    LinearLayout vbox(){
        LinearLayout l=new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    TextView text(
            String s,
            int sp,
            boolean bold,
            int color
    ){
        TextView t=new TextView(this);
        t.setText(s);
        t.setTextSize(sp);
        t.setTextColor(color);

        if(bold){
            t.setTypeface(
                    Typeface.DEFAULT,
                    Typeface.BOLD
            );
        }

        return t;
    }

    Button button(String s){
        Button b=new Button(this);
        b.setText(s);
        b.setTextColor(Color.WHITE);
        b.setBackgroundColor(ORANGE);
        b.setTextSize(15);
        b.setAllCaps(false);
        return b;
    }

    void title(String s){
        TextView t=text(s,21,true,TEXT);
        t.setPadding(0,dp(16),0,dp(7));
        root.addView(t);
    }

    void sub(String s){
        TextView t=text(s,21,true,TEXT);
        t.setPadding(0,dp(16),0,dp(7));
        content.addView(t);
    }

    int dp(int n){
        return(int)(
                n*
                getResources()
                .getDisplayMetrics()
                .density+
                .5f
        );
    }

    void toast(String s){
        Toast.makeText(
                this,
                s,
                Toast.LENGTH_SHORT
        ).show();
    }
}

using System;
using System.Drawing;
using System.Drawing.Drawing2D;
using System.Windows.Forms;

namespace Bondr
{
    /// <summary>Farben und Bausteine für eine ruhige, durchgehende Fläche: keine Rahmen, Ecken 4 px.</summary>
    static class Stil
    {
        public static readonly Color Grund = Color.FromArgb(0xF7, 0xF7, 0xF6);
        public static readonly Color Flaeche = Color.White;
        public static readonly Color Text = Color.FromArgb(0x37, 0x35, 0x2F);
        public static readonly Color Leise = Color.FromArgb(0x86, 0x84, 0x7F);
        public static readonly Color Linie = Color.FromArgb(0xE2, 0xE2, 0xDF);
        public static readonly Color Rand = Color.FromArgb(0xD3, 0xD3, 0xCF);
        public static readonly Color Hover = Color.FromArgb(0xEC, 0xEC, 0xE9);
        public static readonly Color Akzent = Color.FromArgb(0x3B, 0x5B, 0xDB);
        public static readonly Color Warnung = Color.FromArgb(0xC2, 0x5E, 0x0B);
        public static readonly Color Fehler = Color.FromArgb(0xC0, 0x39, 0x2B);
        public const int Ecke = 4;

        public static GraphicsPath Rund(Rectangle r, int radius)
        {
            var p = new GraphicsPath();
            int d = radius * 2;
            p.AddArc(r.X, r.Y, d, d, 180, 90);
            p.AddArc(r.Right - d, r.Y, d, d, 270, 90);
            p.AddArc(r.Right - d, r.Bottom - d, d, d, 0, 90);
            p.AddArc(r.X, r.Bottom - d, d, d, 90, 90);
            p.CloseFigure();
            return p;
        }

        /// <summary>Liste ohne Rahmen, Kopfzeile leise mit feiner Linie darunter.</summary>
        public static void Liste(ListView l)
        {
            l.BorderStyle = BorderStyle.None;
            l.BackColor = Grund;
            l.ForeColor = Text;
            l.OwnerDraw = true;
            l.DrawColumnHeader += (s, e) =>
            {
                using (var b = new SolidBrush(Grund)) e.Graphics.FillRectangle(b, e.Bounds);
                using (var p = new Pen(Linie)) e.Graphics.DrawLine(p, e.Bounds.Left, e.Bounds.Bottom - 1, e.Bounds.Right, e.Bounds.Bottom - 1);
                var f = TextFormatFlags.VerticalCenter | TextFormatFlags.EndEllipsis | TextFormatFlags.NoPrefix |
                        (e.Header.TextAlign == HorizontalAlignment.Right ? TextFormatFlags.Right : TextFormatFlags.Left);
                var r = new Rectangle(e.Bounds.X + 6, e.Bounds.Y, e.Bounds.Width - 12, e.Bounds.Height);
                TextRenderer.DrawText(e.Graphics, e.Header.Text, l.Font, r, Leise, f);
            };
            // Letzte Spalte füllt die Breite, sonst malt Windows rechts einen grauen Kopfrest.
            l.Resize += (s, e) => Fuellen(l);
            l.ColumnWidthChanged += (s, e) => { if (e.ColumnIndex != l.Columns.Count - 1) Fuellen(l); };
            l.DrawItem += (s, e) => { e.DrawDefault = true; };
            l.DrawSubItem += (s, e) => { e.DrawDefault = true; };
        }

        public static void Fuellen(ListView l)
        {
            if (l.Columns.Count == 0) return;
            int summe = 0;
            for (int i = 0; i < l.Columns.Count - 1; i++) summe += l.Columns[i].Width;
            // Nach jeder Aktualisierung aufrufen: die Bildlaufleiste erscheint erst, wenn die Liste voll ist,
            // und ClientSize wird dann schmaler.
            int rest = l.ClientSize.Width - summe - 2;
            var letzte = l.Columns[l.Columns.Count - 1];
            if (rest > 60 && letzte.Width != rest) letzte.Width = rest;
        }

        public static Label Klein(string text)
        {
            return new Label { Text = text, AutoSize = true, ForeColor = Leise };
        }
    }

    /// <summary>Abschnitt ohne Kasten: kleine Überschrift, darunter der Inhalt.</summary>
    sealed class Bereich : Panel
    {
        public Bereich()
        {
            DoubleBuffered = true;
            BackColor = Stil.Grund;
            Padding = new Padding(0, 30, 0, 4);
        }

        protected override void OnPaint(PaintEventArgs e)
        {
            base.OnPaint(e);
            using (var f = new Font(Font.FontFamily, 8f, FontStyle.Bold))
                TextRenderer.DrawText(e.Graphics, Text.ToUpperInvariant(), f, new Point(0, 10), Stil.Leise, TextFormatFlags.NoPrefix);
        }

        protected override void OnTextChanged(EventArgs e)
        {
            base.OnTextChanged(e);
            Invalidate();
        }
    }

    /// <summary>Flacher Knopf mit 4 px Rundung; Haupt = gefüllt im Akzent.</summary>
    sealed class Knopf : Button
    {
        bool ueber, gedrueckt;
        public bool Haupt { get; set; }

        public Knopf()
        {
            SetStyle(ControlStyles.UserPaint | ControlStyles.AllPaintingInWmPaint | ControlStyles.OptimizedDoubleBuffer | ControlStyles.SupportsTransparentBackColor, true);
            FlatStyle = FlatStyle.Flat;
            FlatAppearance.BorderSize = 0;
            BackColor = Color.Transparent;
            Padding = new Padding(10, 2, 10, 2);
            Cursor = Cursors.Hand;
        }

        protected override void OnMouseEnter(EventArgs e) { ueber = true; Invalidate(); base.OnMouseEnter(e); }
        protected override void OnMouseLeave(EventArgs e) { ueber = false; gedrueckt = false; Invalidate(); base.OnMouseLeave(e); }
        protected override void OnMouseDown(MouseEventArgs e) { gedrueckt = true; Invalidate(); base.OnMouseDown(e); }
        protected override void OnMouseUp(MouseEventArgs e) { gedrueckt = false; Invalidate(); base.OnMouseUp(e); }

        protected override void OnPaint(PaintEventArgs e)
        {
            var g = e.Graphics;
            g.Clear(Parent != null ? Parent.BackColor : Stil.Grund);
            g.SmoothingMode = SmoothingMode.AntiAlias;
            var r = new Rectangle(0, 0, Width - 1, Height - 1);
            Color fuell, rand, schrift;
            if (Haupt)
            {
                fuell = gedrueckt ? ControlPaint.Dark(Stil.Akzent, 0.1f) : ueber ? ControlPaint.Light(Stil.Akzent, 0.15f) : Stil.Akzent;
                rand = fuell;
                schrift = Color.White;
            }
            else
            {
                fuell = gedrueckt ? Stil.Hover : ueber ? Color.FromArgb(0xF2, 0xF2, 0xF0) : Stil.Flaeche;
                rand = Stil.Rand;
                schrift = Stil.Text;
            }
            if (!Enabled) { schrift = Stil.Leise; }
            using (var p = Stil.Rund(r, Stil.Ecke))
            {
                using (var b = new SolidBrush(fuell)) g.FillPath(b, p);
                using (var pen = new Pen(rand)) g.DrawPath(pen, p);
            }
            TextRenderer.DrawText(g, Text, Font, r, schrift, TextFormatFlags.HorizontalCenter | TextFormatFlags.VerticalCenter | TextFormatFlags.NoPrefix);
        }
    }
}

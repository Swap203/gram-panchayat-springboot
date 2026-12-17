// Gram Panchayat portal – small, dependency-free enhancements.
(function () {
  // hero slider
  document.querySelectorAll('[data-slider]').forEach(function (sl) {
    var slides = sl.querySelectorAll('.slide'), dots = sl.querySelectorAll('.sl-dots button'), i = 0, timer;
    if (slides.length < 2) return;
    function go(n) {
      slides[i].classList.remove('on'); if (dots[i]) dots[i].classList.remove('on');
      i = (n + slides.length) % slides.length;
      slides[i].classList.add('on'); if (dots[i]) dots[i].classList.add('on');
    }
    function auto() { clearInterval(timer); timer = setInterval(function () { go(i + 1); }, 6000); }
    var p = sl.querySelector('.prev'), n = sl.querySelector('.next');
    if (p) p.onclick = function () { go(i - 1); auto(); };
    if (n) n.onclick = function () { go(i + 1); auto(); };
    dots.forEach(function (d, k) { d.onclick = function () { go(k); auto(); }; });
    var x0 = null;
    sl.addEventListener('touchstart', function (e) { x0 = e.touches[0].clientX; }, { passive: true });
    sl.addEventListener('touchend', function (e) { if (x0 === null) return; var dx = e.changedTouches[0].clientX - x0; if (Math.abs(dx) > 40) { go(i + (dx < 0 ? 1 : -1)); auto(); } x0 = null; });
    auto();
  });

  // "More" dropdown on touch devices
  document.querySelectorAll('.dd-btn').forEach(function (b) {
    b.addEventListener('click', function () { b.parentElement.classList.toggle('open'); });
  });

  // lightbox for photo grids
  var lb = document.querySelector('.lightbox');
  if (lb) {
    var img = lb.querySelector('img'), list = [], cur = 0;
    function show(k) { cur = (k + list.length) % list.length; img.src = list[cur]; lb.hidden = false; }
    document.querySelectorAll('[data-lightbox]').forEach(function (g) {
      g.querySelectorAll('a').forEach(function (a) {
        a.addEventListener('click', function (e) {
          e.preventDefault();
          list = Array.prototype.map.call(g.querySelectorAll('a'), function (x) { return x.href; });
          show(list.indexOf(a.href));
        });
      });
    });
    lb.querySelector('.lb-close').onclick = function () { lb.hidden = true; };
    lb.querySelector('.lb-prev').onclick = function () { show(cur - 1); };
    lb.querySelector('.lb-next').onclick = function () { show(cur + 1); };
    lb.addEventListener('click', function (e) { if (e.target === lb) lb.hidden = true; });
    document.addEventListener('keydown', function (e) {
      if (lb.hidden) return;
      if (e.key === 'Escape') lb.hidden = true;
      if (e.key === 'ArrowLeft') show(cur - 1);
      if (e.key === 'ArrowRight') show(cur + 1);
    });
  }

  // show chosen file names in the application form
  document.querySelectorAll('[data-files]').forEach(function (inp) {
    inp.addEventListener('change', function () {
      var ul = inp.parentElement.querySelector('.file-names');
      if (!ul) return;
      ul.innerHTML = '';
      Array.prototype.forEach.call(inp.files, function (f) {
        var li = document.createElement('li');
        li.textContent = '📄 ' + f.name + ' (' + Math.round(f.size / 1024) + ' KB)';
        ul.appendChild(li);
      });
    });
  });

  // count-up animation for stats
  if ('IntersectionObserver' in window) {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (en) {
        if (!en.isIntersecting) return;
        var el = en.target, txt = el.textContent, m = txt.match(/[\d,]+/);
        io.unobserve(el);
        if (!m) return;
        var target = parseInt(m[0].replace(/,/g, ''), 10), t0 = null;
        if (!target || target > 10000000) return;
        function step(ts) {
          if (!t0) t0 = ts;
          var p = Math.min(1, (ts - t0) / 1200), v = Math.floor(target * (1 - Math.pow(1 - p, 3)));
          el.textContent = txt.replace(m[0], v.toLocaleString('en-IN'));
          if (p < 1) requestAnimationFrame(step); else el.textContent = txt;
        }
        requestAnimationFrame(step);
      });
    }, { threshold: .4 });
    document.querySelectorAll('[data-count]').forEach(function (el) { io.observe(el); });
  }
})();

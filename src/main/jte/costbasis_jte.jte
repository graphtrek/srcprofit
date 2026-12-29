@import co.grtk.srcprofit.dto.CostBasisPeriod
@import co.grtk.srcprofit.dto.CostBasisReportDto
@import co.grtk.srcprofit.dto.CostBasisViewDto
@import co.grtk.srcprofit.dto.PeriodResultDto
@import java.text.NumberFormat
@import java.util.Locale

@param CostBasisReportDto report
@param CostBasisPeriod period
@param PeriodResultDto periodResult = null

!{var usd = NumberFormat.getCurrencyInstance(Locale.US);}
!{var index = 0;}
<div class="pagetitle">
    <h1>Cost Basis Calc</h1>
    <nav>
        <ol class="breadcrumb">
            <li class="breadcrumb-item"><a href="/">Home</a></li>
            <li class="breadcrumb-item active">Cost Basis Calc</li>
        </ol>
    </nav>
</div><!-- End Page Title -->

<style>
    table.costbasis { font-size: .75rem; width: 100%; }
    table.costbasis > :not(caption) > tr > * { padding: .3rem .2rem; }
    table.costbasis thead th { white-space: normal; vertical-align: bottom; hyphens: manual; }
    table.costbasis thead .dt-column-order { display: none; }
    table.costbasis .badge { font-size: .65rem; }
</style>

<section class="section dashboard">
    <div class="row">
        <div class="col-lg-12">
            <div class="card recent-sales overflow-auto">
                <div class="card-body">
                    <h5 class="card-title">Positions <span>| CostBasis = Purchase − Premium − Dividend</span></h5>

                    <div class="small text-muted mb-3">
                        <div><strong>Total ROI</strong> = P&amp;L ÷ capital × 100</div>
                        <div><strong>Annual ROI</strong> = Total ROI × 365 ÷ days held (linear, not compounded)</div>
                        <ul class="mb-0">
                            <li>P&amp;L: what you would get by closing everything now (shares at market price, open options at IBKR mark), less purchase cost, plus premium and dividends. For closed symbols it is the realized result.</li>
                            <li>Capital: the Purchase value (cost of held shares + strike value of sold puts). For closed symbols: the larger of the share purchases and the most cash securing sold puts at one time.</li>
                            <li>Days held: from the first trade until today, at most the length of the selected period. For closed symbols: from the first to the last trade counted.</li>
                            <li>Total row: sum of P&amp;L ÷ sum of capital. Its annual figure weights each symbol's capital by its days held.</li>
                        </ul>
                    </div>

                    <div class="btn-group btn-group-sm mb-3" role="group" aria-label="Period">
                        @for(CostBasisPeriod option : CostBasisPeriod.values())
                            <button type="button" class="btn ${option == period ? "btn-primary" : "btn-outline-primary"}"
                                    hx-indicator="#spinner"
                                    hx-get="/costbasis?period=${option.name()}"
                                    hx-target="#main"
                                    hx-swap="innerHTML">${option.label()}</button>
                        @endfor
                    </div>
                    <button type="button" id="costBasisPnlChart" class="btn btn-sm btn-primary mb-3 ms-2"
                            data-period="${period.label()}">P&amp;L chart</button>

                    @if(periodResult != null)
                        <div class="alert ${periodResult.result().signum() < 0 ? "alert-warning" : "alert-success"} py-2">
                            <strong>Account result, ${period.label()}: ${usd.format(periodResult.result())}</strong>
                            <div class="small">
                                Account value ${usd.format(periodResult.endValue())} (${periodResult.endDate().toString()})
                                − ${usd.format(periodResult.startValue())} (${periodResult.startDate().toString()})
                                − deposits and withdrawals ${usd.format(periodResult.deposits())}
                            </div>
                        </div>
                    @endif
                    <div class="small text-muted mb-3">The table is not a result of the selected period: what is still held counts from its purchase.</div>

                    <table id="datatableCostBasis" class="table table-striped table-sm costbasis">
                        <thead>
                        <tr>
                            <th scope="col">Symbol</th>
                            <th scope="col">Shares</th>
                            <th scope="col">Options</th>
                            <th scope="col">Pur&shy;chase</th>
                            <th scope="col">Pre&shy;mium</th>
                            <th scope="col">Dividend</th>
                            <th scope="col">Total / share</th>
                            <th scope="col">Market price</th>
                            <th scope="col">Cost&shy;Basis</th>
                            <th scope="col">Market value</th>
                            <th scope="col">P&amp;L</th>
                            <th scope="col">Total ROI</th>
                            <th scope="col">Annual ROI</th>
                        </tr>
                        </thead>
                        <tbody>
                        @for(CostBasisViewDto row : report.rows())
                            <tr style="cursor: pointer;" data-detail="costbasis-detail-${index}"
                                data-symbol="${row.symbol()}"
                                data-pnl="${row.profitOrLoss() != null ? row.profitOrLoss().toPlainString() : ""}"
                                data-stock="${row.stockPnl() != null ? row.stockPnl().toPlainString() : "0"}"
                                data-options="${row.optionPnl() != null ? row.optionPnl().toPlainString() : "0"}"
                                data-dividend="${row.profitOrLoss() != null ? row.adjustment().toPlainString() : "0"}"
                                data-capital="${row.totalRoiPercent() != null ? row.roiCapital().toPlainString() : "0"}"
                                data-profit="${row.totalRoiPercent() != null ? row.profitOrLoss().toPlainString() : "0"}"
                                data-days="${row.days() != null ? row.days() : 0}">
                                <td class="text-uppercase">
                                    ${row.symbol()}
                                </td>
                                <td>${row.stockQuantity().signum() != 0 ? row.stockQuantity().stripTrailingZeros().toPlainString() : ""}</td>
                                <td>${row.openOptions()}</td>
                                <td>${usd.format(row.purchaseValue())}</td>
                                <td>${usd.format(row.premium())}</td>
                                <td>${usd.format(row.adjustment())}</td>
                                <td>${row.totalPerShare() != null ? usd.format(row.totalPerShare()) : ""}</td>
                                @if(row.marketPrice() == null || row.totalPerShare() == null)
                                    <td>${row.marketPrice() != null ? usd.format(row.marketPrice()) : ""}</td>
                                @elseif(row.marketPrice().compareTo(row.totalPerShare()) >= 0)
                                    <td class="table-success">${usd.format(row.marketPrice())}</td>
                                @else
                                    <td class="table-warning">${usd.format(row.marketPrice())}</td>
                                @endif
                                <td>@if(!"closed".equals(row.openOptions()))<strong>${usd.format(row.total())}</strong>@endif</td>
                                <td>${row.marketValue() != null ? usd.format(row.marketValue()) : ""}</td>
                                @if(row.profitOrLoss() == null)
                                    <td></td>
                                @elseif(row.profitOrLoss().signum() >= 0)
                                    <td class="table-success">${usd.format(row.profitOrLoss())}</td>
                                @else
                                    <td class="table-warning">${usd.format(row.profitOrLoss())}</td>
                                @endif
                                @if(row.totalRoiPercent() == null)
                                    <td></td>
                                @elseif(row.totalRoiPercent().signum() >= 0)
                                    <td class="table-success">${row.totalRoiPercent().toPlainString()}%</td>
                                @else
                                    <td class="table-warning">${row.totalRoiPercent().toPlainString()}%</td>
                                @endif
                                @if(row.annualizedRoiPercent() == null)
                                    <td></td>
                                @elseif(row.annualizedRoiPercent() >= 0)
                                    <td class="table-success">${row.annualizedRoiPercent()}%</td>
                                @else
                                    <td class="table-warning">${row.annualizedRoiPercent()}%</td>
                                @endif
                            </tr>
                            !{index++;}
                        @endfor
                        </tbody>
                        <tfoot>
                        <tr>
                            <th class="text-end">Listed total:</th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                            <th></th>
                        </tr>
                        </tfoot>
                    </table>

                    !{index = 0;}
                    @for(CostBasisViewDto row : report.rows())
                        <template id="costbasis-detail-${index}">
                            @if(!"closed".equals(row.openOptions()))
                                <div class="d-flex flex-wrap gap-4 p-2">
                                    <div>
                                        <span class="text-muted">Premium + Dividend</span><br>
                                        <strong>${usd.format(row.income())}</strong>
                                    </div>
                                    @if(row.incomeYieldPercent() != null)
                                        <div>
                                            <span class="text-muted">Yield on capital ${usd.format(row.roiCapital())}</span><br>
                                            <strong>${row.incomeYieldPercent().toPlainString()}%</strong>
                                            @if(row.annualizedIncomeYieldPercent() != null)
                                                (${row.annualizedIncomeYieldPercent().toPlainString()}% a year)
                                            @endif
                                        </div>
                                    @endif
                                    @if(row.marketYieldPercent() != null)
                                        <div>
                                            <span class="text-muted">Yield of market value</span><br>
                                            <strong class="${row.marketYieldPercent().signum() < 0 ? "text-danger" : "text-success"}">${row.marketYieldPercent().toPlainString()}%</strong>
                                        </div>
                                    @endif
                                    @if(row.totalPerShare() != null)
                                        <div class="ms-auto align-self-center">
                                            <button type="button" class="btn btn-sm btn-primary costbasis-chart"
                                                    data-symbol="${row.symbol()}"
                                                    data-cost="${row.totalPerShare().toPlainString()}">Chart</button>
                                        </div>
                                    @endif
                                </div>
                            @endif
                            <table class="table table-sm mb-0">
                                <thead>
                                <tr>
                                    <th>Item</th>
                                    <th>Qty</th>
                                    <th>Purchase</th>
                                    <th>Premium</th>
                                    <th>Dividend</th>
                                    <th>Market value</th>
                                </tr>
                                </thead>
                                <tbody>
                                @for(CostBasisViewDto.Line line : row.lines())
                                    <tr>
                                        <td>${line.label()}</td>
                                        <td>${line.quantity() != null ? line.quantity().stripTrailingZeros().toPlainString() : ""}</td>
                                        <td>${line.purchaseValue() != null ? usd.format(line.purchaseValue()) : ""}</td>
                                        <td>${line.premium() != null ? usd.format(line.premium()) : ""}</td>
                                        <td>${line.adjustment() != null ? usd.format(line.adjustment()) : ""}</td>
                                        <td>${line.marketValue() != null ? usd.format(line.marketValue()) : ""}</td>
                                    </tr>
                                @endfor
                                </tbody>
                            </table>
                        </template>
                        !{index++;}
                    @endfor
                </div>
            </div>
        </div>

        @if(!report.unallocated().isEmpty())
            <div class="col-lg-6">
                <div class="card">
                    <div class="card-body">
                        <h5 class="card-title">Items not linked to a symbol <span>| not included in the rows above</span></h5>
                        <table class="table table-sm">
                            <thead>
                            <tr>
                                <th>Currency</th>
                                <th>Type</th>
                                <th class="text-end">Amount</th>
                            </tr>
                            </thead>
                            <tbody>
                            @for(var item : report.unallocated())
                                <tr>
                                    <td>${item.currency()}</td>
                                    <td>${item.type()}</td>
                                    <td class="text-end">${item.amount().toPlainString()}</td>
                                </tr>
                            @endfor
                            </tbody>
                            <tfoot>
                            @if(report.unallocatedUsd() != null)
                                <tr>
                                    <th colspan="2">Total (USD)</th>
                                    <th class="text-end">${usd.format(report.unallocatedUsd())}</th>
                                </tr>
                            @endif
                            @if(report.unallocatedHuf() != null)
                                <tr>
                                    <th colspan="2">Total (HUF)
                                        <span class="text-muted small">${report.usdHufRate().toPlainString()} HUF/USD, ${report.usdHufDate().toString()}</span>
                                    </th>
                                    <th class="text-end">${String.format("%,d HUF", report.unallocatedHuf().longValue())}</th>
                                </tr>
                            @endif
                            </tfoot>
                        </table>
                    </div>
                </div>
            </div>
        @endif
    </div>
</section>

<div class="modal fade" id="costBasisChartModal" tabindex="-1">
    <div class="modal-dialog modal-xl">
        <div class="modal-content">
            <div class="modal-header">
                <h5 class="modal-title">Chart</h5>
                <button type="button" class="btn-close" data-bs-dismiss="modal" aria-label="Close"></button>
            </div>
            <div class="modal-body" style="min-height: 470px;">
                <div id="costBasisChartSummary" class="d-flex flex-wrap gap-4 mb-2 d-none"></div>
                <div id="costBasisChart"></div>
            </div>
        </div>
    </div>
</div>

<script>
    $( document ).ready(function() {
        const usd = new Intl.NumberFormat('en-US', {style: 'currency', currency: 'USD'});
        const toNumber = function (value) {
            return parseFloat(String(value).replace(/[$,]/g, '')) || 0;
        };

        const table = new DataTable('#datatableCostBasis', {
            pageLength: -1,
            autoWidth: false,
            order: [[0, 'asc']],
            footerCallback: function () {
                const api = this.api();
                [3, 4, 5, 8, 9, 10].forEach(function (column) {
                    const sum = api.column(column, {search: 'applied'}).data()
                        .reduce(function (total, cell) {
                            // the total column is wrapped in <strong>
                            return total + toNumber(String(cell).replace(/<[^>]*>/g, ''));
                        }, 0);
                    $(api.column(column).footer()).html('<strong>' + usd.format(sum) + '</strong>');
                });

                // Portfolio ROI: total profit on total capital; annual one weights each row by its days held
                let profit = 0, capital = 0, datedProfit = 0, capitalDays = 0;
                api.rows({search: 'applied'}).nodes().each(function (row) {
                    const rowCapital = Number(row.dataset.capital);
                    const rowDays = Number(row.dataset.days);
                    profit += Number(row.dataset.profit);
                    capital += rowCapital;
                    if (rowCapital > 0 && rowDays > 0) {
                        datedProfit += Number(row.dataset.profit);
                        capitalDays += rowCapital * rowDays;
                    }
                });
                $(api.column(11).footer()).html(capital ? '<strong>' + (profit * 100 / capital).toFixed(1) + '%</strong>' : '');
                $(api.column(12).footer()).html(capitalDays ? '<strong>' + Math.round(datedProfit * 36500 / capitalDays) + '%</strong>' : '');
            }
        });

        $('#datatableCostBasis tbody').on('click', 'tr[data-detail]', function () {
            const row = table.row(this);
            if (row.child.isShown()) {
                row.child.hide();
            } else {
                row.child(document.getElementById(this.dataset.detail).innerHTML).show();
            }
        });

        const modalElement = document.getElementById('costBasisChartModal');
        const chartElement = document.getElementById('costBasisChart');
        const summaryElement = document.getElementById('costBasisChartSummary');
        let chart = null;
        let selected = null;

        const symbolPnl = () => table.rows({search: 'applied'}).nodes().toArray()
            .filter(row => row.dataset.pnl !== '')
            .map(row => ({name: row.dataset.symbol, pnl: Number(row.dataset.pnl), stock: Number(row.dataset.stock),
                options: Number(row.dataset.options), dividend: Number(row.dataset.dividend)}))
            .sort((a, b) => b.pnl - a.pnl);
        const totalOf = (symbols, field) => symbols.reduce((total, bar) => total + bar[field], 0);
        const pnlParts = [
            {name: 'Stock price', field: 'stock', color: '#4154f1'},
            {name: 'Options', field: 'options', color: '#ff9f1c'},
            {name: 'Dividends / tax', field: 'dividend', color: '#2ec4b6'}
        ];

        const showSummary = function (symbols) {
            const item = (label, value, color) => '<div><span style="display:inline-block;width:.7rem;height:.7rem;background:'
                + color + '"></span> <span class="text-muted">' + label + '</span><br><strong class="'
                + (value < 0 ? 'text-danger' : 'text-success') + '">' + usd.format(value) + '</strong></div>';
            summaryElement.innerHTML = pnlParts
                .map(part => item(part.name, totalOf(symbols, part.field), part.color)).join('')
                + item('Total', totalOf(symbols, 'pnl'), 'transparent');
            summaryElement.classList.remove('d-none');
        };

        const drawPnlChart = async function () {
            const symbols = symbolPnl();
            if (!symbols.length) {
                chartElement.textContent = 'No P&L for this period';
                return;
            }
            showSummary(symbols);
            const total = {name: 'TOTAL'};
            [...pnlParts.map(part => part.field), 'pnl'].forEach(field => total[field] = totalOf(symbols, field));
            const bars = [total, ...symbols];
            // Small segments get no label, it would not fit
            const largest = Math.max(...bars.flatMap(bar => pnlParts.map(part => Math.abs(bar[part.field]))));
            chartElement.textContent = '';
            chart = new ApexCharts(chartElement, {
                chart: {type: 'bar', stacked: true, height: Math.max(450, bars.length * 24 + 80), animations: {enabled: false}, background: 'transparent'},
                theme: {mode: document.documentElement.getAttribute('data-theme') || 'light'},
                series: pnlParts.map(part => ({name: part.name, data: bars.map(bar => bar[part.field])})),
                colors: pnlParts.map(part => part.color),
                plotOptions: {bar: {horizontal: true, barHeight: '75%'}},
                dataLabels: {enabled: true, formatter: value => Math.abs(value) >= largest * 0.08 ? usd.format(value) : ''},
                // The net result of each bar is part of its name, the segments can have opposite signs
                xaxis: {categories: bars.map(bar => bar.name + '  ' + usd.format(bar.pnl)),
                    labels: {formatter: value => usd.format(value)}},
                yaxis: {labels: {maxWidth: 220}},
                legend: {position: 'top'},
                tooltip: {shared: true, intersect: false, y: {formatter: value => usd.format(value)}}
            });
            await chart.render();
        };

        const drawChart = async function () {
            if (selected.pnl) {
                return drawPnlChart();
            }
            const symbol = selected.symbol;
            const cost = Number(selected.cost);
            chartElement.textContent = 'Loading...';
            try {
                const response = await fetch('/costbasis/bars/' + encodeURIComponent(symbol));
                if (!response.ok) {
                    throw new Error('HTTP ' + response.status);
                }
                const bars = await response.json();
                if (symbol !== selected.symbol) {
                    return;
                }
                if (!bars.length) {
                    chartElement.textContent = 'No price history for ' + symbol;
                    return;
                }
                const time = bar => new Date(bar.t).getTime();
                // An average without enough history has no points and is left out
                const averages = [
                    {name: 'MA 50', field: 'sma50', color: '#ff9f1c'},
                    {name: 'MA 100', field: 'sma100', color: '#9b5de5'},
                    {name: 'MA 200', field: 'sma200', color: '#2ec4b6'}
                ].filter(average => bars.some(bar => bar[average.field] !== null));
                const averageValues = averages.flatMap(average =>
                    bars.map(bar => bar[average.field]).filter(value => value !== null));
                // The axis must reach the cost basis even when the price never traded there
                const low = Math.min(cost, ...bars.map(bar => bar.l), ...averageValues);
                const high = Math.max(cost, ...bars.map(bar => bar.h), ...averageValues);
                const margin = (high - low) * 0.05;
                chartElement.textContent = '';
                chart = new ApexCharts(chartElement, {
                    chart: {type: 'line', height: 450, animations: {enabled: false}, background: 'transparent'},
                    theme: {mode: document.documentElement.getAttribute('data-theme') || 'light'},
                    series: [
                        {name: symbol, type: 'candlestick', data: bars.map(bar => ({x: time(bar), y: [bar.o, bar.h, bar.l, bar.c]}))},
                        ...averages.map(average => ({name: average.name, type: 'line', data: bars.map(bar => ({x: time(bar), y: bar[average.field]}))}))
                    ],
                    colors: ['#00b746', ...averages.map(average => average.color)],
                    stroke: {width: [1, ...averages.map(() => 2)]},
                    xaxis: {type: 'datetime'},
                    yaxis: {min: low - margin, max: high + margin, labels: {formatter: value => usd.format(value)}},
                    annotations: {
                        yaxis: [{
                            y: cost,
                            borderColor: '#4154f1',
                            borderWidth: 2,
                            strokeDashArray: 0,
                            label: {text: 'Cost basis ' + usd.format(cost), style: {color: '#fff', background: '#4154f1'}}
                        }]
                    }
                });
                await chart.render();
            } catch (error) {
                console.error('Cost basis chart failed', error);
                chartElement.textContent = 'Could not load the price history for ' + symbol;
            }
        };

        $('#datatableCostBasis tbody').on('click', '.costbasis-chart', function () {
            selected = {symbol: this.dataset.symbol, cost: this.dataset.cost};
            modalElement.querySelector('.modal-title').textContent = selected.symbol + ' - daily, 1 year';
            bootstrap.Modal.getOrCreateInstance(modalElement).show();
        });
        document.getElementById('costBasisPnlChart').addEventListener('click', function () {
            selected = {pnl: true};
            modalElement.querySelector('.modal-title').textContent = 'P&L - ' + this.dataset.period;
            bootstrap.Modal.getOrCreateInstance(modalElement).show();
        });
        // ApexCharts needs the visible width, so draw only after the modal is shown
        modalElement.addEventListener('shown.bs.modal', drawChart);
        modalElement.addEventListener('hidden.bs.modal', function () {
            if (chart) {
                chart.destroy();
                chart = null;
            }
            chartElement.textContent = '';
            summaryElement.classList.add('d-none');
            summaryElement.innerHTML = '';
        });

        totalSeconds = 0;
    });
</script>

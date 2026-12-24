@import co.grtk.srcprofit.dto.CostBasisReportDto
@import co.grtk.srcprofit.dto.CostBasisViewDto
@import java.text.NumberFormat
@import java.util.Locale

@param CostBasisReportDto report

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
                            <th class="text-end">Total:</th>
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
                            <table class="table table-sm mb-0">
                                <thead>
                                <tr>
                                    <th>Item</th>
                                    <th>Qty</th>
                                    <th>Purchase</th>
                                    <th>Premium</th>
                                    <th>Dividend</th>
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

        totalSeconds = 0;
    });
</script>
